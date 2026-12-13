package dev.revisia.quiz.service;

import dev.revisia.common.error.ApiException;
import dev.revisia.common.security.CurrentUser;
import dev.revisia.common.storage.FileStorage;
import dev.revisia.quiz.client.AiClient.GeneratedQuestion;
import dev.revisia.quiz.client.AiClient.GeneratedQuiz;
import dev.revisia.quiz.client.CourseClient;
import dev.revisia.quiz.client.CourseClient.CourseText;
import dev.revisia.quiz.domain.Question;
import dev.revisia.quiz.domain.QuestionType;
import dev.revisia.quiz.domain.Quiz;
import dev.revisia.quiz.domain.QuizStatus;
import dev.revisia.quiz.dto.QuizInputs.ChoiceInput;
import dev.revisia.quiz.dto.QuizInputs.GenerateQuizRequest;
import dev.revisia.quiz.dto.QuizInputs.QuestionInput;
import dev.revisia.quiz.dto.QuizViews.QuizSummary;
import dev.revisia.quiz.dto.QuizViews.StudentQuiz;
import dev.revisia.quiz.dto.QuizViews.TeacherQuestion;
import dev.revisia.quiz.dto.QuizViews.TeacherQuiz;
import dev.revisia.quiz.repository.QuestionRepository;
import dev.revisia.quiz.repository.QuizRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

/**
 * Règles métier des quiz. Toutes les vérifications de droits et d'état sont faites ICI, côté backend :
 * - seul l'enseignant propriétaire voit et modifie son quiz ;
 * - un quiz n'est modifiable qu'en DRAFT ;
 * - un étudiant ne voit que des quiz PUBLISHED, sans les bonnes réponses.
 */
// [EXPLICATION] LOGIQUE MÉTIER des quiz : toutes les règles et tous les contrôles de droits sont ICI (côté
// serveur).
@Service
public class QuizService {

    public static final String QUESTION_IMAGE_FOLDER = "questions";

    private final QuizRepository quizzes;
    private final QuestionRepository questions;
    private final CourseClient courseClient;
    private final ApplicationEventPublisher events;
    private final FileStorage storage;

    public QuizService(QuizRepository quizzes, QuestionRepository questions, CourseClient courseClient,
                       ApplicationEventPublisher events, FileStorage storage) {
        this.quizzes = quizzes;
        this.questions = questions;
        this.courseClient = courseClient;
        this.events = events;
        this.storage = storage;
    }

    // ===================== Génération (enseignant) =====================

    /** Crée le quiz en GENERATING et rend la main tout de suite ; l'IA travaille en arrière-plan. */
    @Transactional
    // [EXPLICATION] ÉTAPE 1 de la génération (bouton « Générer ») :
    // 1) récupère le texte du cours chez course-service, 2) crée le quiz en GENERATING,
    // 3) publie un événement pour le worker, 4) répond TOUT DE SUITE (202). L'IA travaille ensuite en
    // arrière-plan.
    public QuizSummary requestGeneration(CurrentUser teacher, GenerateQuizRequest request) {
        teacher.requireTeacher();
        CourseText course = courseClient.courseText(request.courseId());
        if (!course.teacherId().equals(teacher.id())) {
            throw ApiException.forbidden("Ce cours appartient à un autre enseignant.");
        }
        // Idempotence : un double clic ne lance pas deux générations.
        // [EXPLICATION] Anti double-clic : une seule génération à la fois pour un même cours.
        if (quizzes.existsByCourseIdAndTeacherIdAndStatus(course.id(), teacher.id(), QuizStatus.GENERATING)) {
            throw ApiException.conflict("Une génération est déjà en cours pour ce cours.");
        }
        Quiz quiz = quizzes.save(new Quiz(course.id(), teacher.id(), "Quiz – " + course.title(),
                request.difficulty(), request.questionCount()));
        // [EXPLICATION] Événement lu par QuizGenerationWorker, seulement APRÈS l'enregistrement en base
        // (AFTER_COMMIT).
        events.publishEvent(new GenerationRequestedEvent(quiz.getId(), teacher.id(), course.text(),
                request.questionCount(), request.difficulty()));
        return QuizSummary.from(quiz);
    }

    /** Relance d'une génération échouée. */
    @Transactional
    public QuizSummary retryGeneration(CurrentUser teacher, long quizId) {
        Quiz quiz = owned(teacher, quizId);
        if (quiz.getStatus() != QuizStatus.FAILED) {
            throw ApiException.conflict("Seul un quiz en échec peut être relancé.");
        }
        CourseText course = courseClient.courseText(quiz.getCourseId());
        quiz.setStatus(QuizStatus.GENERATING);
        quiz.setFailureReason(null);
        events.publishEvent(new GenerationRequestedEvent(quiz.getId(), teacher.id(), course.text(),
                quiz.getRequestedCount(), quiz.getDifficulty()));
        return QuizSummary.from(quiz);
    }

    /** Appelé par le worker : ajoute les questions valides proposées par l'IA, passe en DRAFT. */
    @Transactional
    // [EXPLICATION] ÉTAPE 3 : appelée par le worker quand l'IA a répondu.
    // On garde seulement les questions valides (QuestionRules), puis le quiz passe en DRAFT (ou FAILED s'il
    // n'en reste aucune).
    public QuizSummary completeGeneration(long quizId, GeneratedQuiz generated) {
        Quiz quiz = quizzes.findById(quizId).orElse(null);
        if (quiz == null || quiz.getStatus() != QuizStatus.GENERATING) return null; // supprimé entre-temps
        if (generated != null && generated.questions() != null) {
            for (GeneratedQuestion g : generated.questions()) {
                QuestionInput input = fromAi(g);
                try {
                    QuestionRules.validate(input);
                } catch (ApiException invalid) {
                    continue; // question mal formée : écartée, l'enseignant n'en verra que des valides
                }
                Question question = new Question(input.statement().strip(), input.explanation(), true);
                question.replaceChoices(QuestionRules.toChoices(input));
                quiz.addQuestion(question);
            }
        }
        if (quiz.getQuestions().isEmpty()) {
            quiz.setStatus(QuizStatus.FAILED);
            quiz.setFailureReason("L'IA n'a proposé aucune question exploitable. Réessayez.");
        } else {
            quiz.setStatus(QuizStatus.DRAFT);
        }
        return QuizSummary.from(quiz);
    }

    @Transactional
    public QuizSummary failGeneration(long quizId, String reason) {
        Quiz quiz = quizzes.findById(quizId).orElse(null);
        if (quiz == null || quiz.getStatus() != QuizStatus.GENERATING) return null;
        quiz.setStatus(QuizStatus.FAILED);
        quiz.setFailureReason(reason);
        return QuizSummary.from(quiz);
    }

    private static QuestionInput fromAi(GeneratedQuestion g) {
        List<String> texts = g.choices() == null ? List.of() : g.choices();
        List<ChoiceInput> choices = IntStream.range(0, texts.size())
                .mapToObj(i -> new ChoiceInput(texts.get(i), i == g.correctIndex()))
                .toList();
        return new QuestionInput(g.statement(), g.explanation(), choices, QuestionType.SINGLE_CHOICE); // l'IA produit des QCM
    }

    // ===================== Relecture (enseignant) =====================

    @Transactional(readOnly = true)
    public List<QuizSummary> mine(CurrentUser teacher) {
        teacher.requireTeacher();
        return quizzes.findByTeacherIdOrderByCreatedAtDesc(teacher.id()).stream().map(QuizSummary::from).toList();
    }

    @Transactional(readOnly = true)
    public TeacherQuiz teacherQuiz(CurrentUser teacher, long quizId) {
        return TeacherQuiz.from(owned(teacher, quizId));
    }

    @Transactional
    public TeacherQuiz rename(CurrentUser teacher, long quizId, String title) {
        Quiz quiz = editable(teacher, quizId);
        if (title == null || title.isBlank()) throw ApiException.badRequest("Le titre est obligatoire.");
        quiz.setTitle(title.strip());
        return TeacherQuiz.from(quiz);
    }

    @Transactional
    // [EXPLICATION] Relecture : l'enseignant modifie une question (appelé par la mutation GraphQL
    // updateQuestion).
    public TeacherQuestion updateQuestion(CurrentUser teacher, long questionId, QuestionInput input) {
        Question question = editableQuestion(teacher, questionId);
        QuestionRules.validate(input);
        question.setType(input.type());
        question.setStatement(input.statement().strip());
        question.setExplanation(input.explanation());
        question.replaceChoices(QuestionRules.toChoices(input));
        questions.flush(); // pour obtenir les ids des nouveaux choix
        return TeacherQuestion.from(question);
    }

    @Transactional
    public TeacherQuestion addQuestion(CurrentUser teacher, long quizId, QuestionInput input) {
        Quiz quiz = editable(teacher, quizId);
        QuestionRules.validate(input);
        Question question = new Question(input.statement().strip(), input.explanation(), false);
        question.setType(input.type());
        question.replaceChoices(QuestionRules.toChoices(input));
        quiz.addQuestion(question);
        quizzes.flush();
        return TeacherQuestion.from(question);
    }

    @Transactional
    public boolean deleteQuestion(CurrentUser teacher, long questionId) {
        Question question = editableQuestion(teacher, questionId);
        question.getQuiz().removeQuestion(question);
        return true;
    }

    @Transactional
    public TeacherQuestion setQuestionImage(CurrentUser teacher, long questionId, MultipartFile image) {
        Question question = editableQuestion(teacher, questionId);
        question.setImageFile(storage.save(QUESTION_IMAGE_FOLDER, image, FileStorage.IMAGE_TYPES));
        return TeacherQuestion.from(question);
    }

    /** L'enseignant DÉCIDE : seul ce passage rend le quiz visible aux étudiants. */
    @Transactional
    // [EXPLICATION] PUBLICATION : seul l'enseignant décide. Le quiz passe en PUBLISHED et devient visible par
    // les étudiants.
    public QuizSummary publish(CurrentUser teacher, long quizId) {
        Quiz quiz = editable(teacher, quizId);
        if (quiz.getQuestions().isEmpty()) {
            throw ApiException.badRequest("Impossible de publier un quiz sans question.");
        }
        quiz.setStatus(QuizStatus.PUBLISHED);
        quiz.setPublishedAt(Instant.now());
        return QuizSummary.from(quiz);
    }

    @Transactional
    public void delete(CurrentUser teacher, long quizId) {
        Quiz quiz = owned(teacher, quizId);
        if (quiz.getStatus() == QuizStatus.PUBLISHED) {
            throw ApiException.conflict("Un quiz publié ne peut pas être supprimé (des étudiants l'ont peut-être passé).");
        }
        quizzes.delete(quiz);
    }

    // ===================== Étudiant =====================

    @Transactional(readOnly = true)
    public List<QuizSummary> published(Long courseId) {
        List<Quiz> list = courseId == null
                ? quizzes.findByStatusOrderByPublishedAtDesc(QuizStatus.PUBLISHED)
                : quizzes.findByStatusAndCourseIdOrderByPublishedAtDesc(QuizStatus.PUBLISHED, courseId);
        return list.stream().map(QuizSummary::from).toList();
    }

    /** Quiz à passer : publié uniquement, et SANS les bonnes réponses. */
    @Transactional(readOnly = true)
    // [EXPLICATION] Quiz pour l'ÉTUDIANT : seulement s'il est publié, et sans les bonnes réponses.
    public StudentQuiz studentQuiz(long quizId) {
        Quiz quiz = quizzes.findById(quizId)
                .filter(q -> q.getStatus() == QuizStatus.PUBLISHED)
                .orElseThrow(() -> ApiException.notFound("Quiz introuvable."));
        return StudentQuiz.from(quiz);
    }

    // ===================== Interne (gRPC) =====================

    @Transactional(readOnly = true)
    // [EXPLICATION] Pour gRPC : le quiz AVEC les bonnes réponses, demandé par attempt-service pour corriger.
    public Quiz quizWithAnswers(long quizId) {
        Quiz quiz = quizzes.findById(quizId).orElseThrow(() -> ApiException.notFound("Quiz introuvable."));
        quiz.getQuestions().forEach(q -> q.getChoices().size()); // charge les choix dans la transaction
        return quiz;
    }

    @Transactional(readOnly = true)
    public long countByCourse(long courseId) {
        return quizzes.countByCourseId(courseId);
    }

    @Transactional(readOnly = true)
    public List<Long> publishedIds() {
        return new ArrayList<>(quizzes.findByStatusOrderByPublishedAtDesc(QuizStatus.PUBLISHED).stream()
                .map(Quiz::getId).toList());
    }

    // ===================== Contrôles d'accès =====================

    // [EXPLICATION] Contrôle d'accès : il faut être enseignant ET propriétaire du quiz, sinon 403.
    private Quiz owned(CurrentUser teacher, long quizId) {
        teacher.requireTeacher();
        Quiz quiz = quizzes.findById(quizId).orElseThrow(() -> ApiException.notFound("Quiz introuvable."));
        if (!quiz.isOwnedBy(teacher.id())) throw ApiException.forbidden("Ce quiz appartient à un autre enseignant.");
        return quiz;
    }

    // [EXPLICATION] Contrôle d'état : on ne modifie qu'un BROUILLON (DRAFT), sinon 409.
    private Quiz editable(CurrentUser teacher, long quizId) {
        Quiz quiz = owned(teacher, quizId);
        if (quiz.getStatus() != QuizStatus.DRAFT) {
            throw ApiException.conflict("Seul un brouillon peut être modifié (statut actuel : " + quiz.getStatus() + ").");
        }
        return quiz;
    }

    private Question editableQuestion(CurrentUser teacher, long questionId) {
        Question question = questions.findById(questionId)
                .orElseThrow(() -> ApiException.notFound("Question introuvable."));
        editable(teacher, question.getQuiz().getId());
        return question;
    }
}
