// [FRONTEND] Types des données échangées avec le backend (miroir des DTO Java).

// [EXPLICATION] Ce fichier ne contient PAS de base de données : il décrit seulement la FORME des données que
// le backend renvoie en JSON
// (comme les DTO Java). TypeScript s'en sert pour vérifier le code et pour l'autocomplétion.
export type Role = 'TEACHER' | 'STUDENT' | 'ADMIN';
export type QuizStatus = 'GENERATING' | 'DRAFT' | 'PUBLISHED' | 'FAILED';
export type Difficulty = 'EASY' | 'MEDIUM' | 'HARD';
/** QCM à une réponse, plusieurs bonnes réponses, ou Vrai/Faux. */
export type QuestionType = 'SINGLE_CHOICE' | 'MULTIPLE_CHOICE' | 'TRUE_FALSE';

/** approved = false : compte enseignant en attente de l'administrateur. */
// [EXPLICATION] Un utilisateur, tel que user-service le renvoie.
export interface User { id: number; email: string; name: string; role: Role; approved: boolean; avatarUrl: string | null; createdAt: string; }
/** token = null : inscription d'un enseignant, en attente de validation. */
export interface AuthResponse { token: string | null; expiresInSeconds: number; user: User; }

// [EXPLICATION] Un cours, tel que course-service le renvoie.
export interface Course {
  id: number;
  title: string;
  description: string | null;
  pageCount: number;
  coverUrl: string | null;
  pdfUrl: string;
}

// [EXPLICATION] Résumé d'un quiz (listes « Mes quiz » et catalogue), renvoyé par quiz-service.
export interface QuizSummary {
  id: number;
  courseId: number;
  title: string;
  difficulty: Difficulty;
  status: QuizStatus;
  questionCount: number;
  requestedCount: number;
  failureReason: string | null;
  createdAt: string;
}

// ----- Relecture (enseignant, GraphQL : les ID arrivent en texte) -----
export interface Choice { id: string; text: string; correct: boolean; }
export interface Question {
  id: string;
  type: QuestionType;
  statement: string;
  explanation: string | null;
  imageUrl: string | null;
  aiGenerated: boolean;
  choices: Choice[];
}
export interface TeacherQuiz { id: string; title: string; difficulty: Difficulty; status: QuizStatus; questions: Question[]; }
export interface QuestionInput { type: QuestionType; statement: string; explanation: string | null; choices: { text: string; correct: boolean }[]; }

// ----- Passage du quiz (étudiant, SANS les bonnes réponses) -----
// [EXPLICATION] Version ÉTUDIANT d'un quiz : les réponses n'ont pas de champ correct, l'étudiant ne peut donc
// pas voir la bonne réponse.
export interface StudentChoice { id: number; text: string; }
export interface StudentQuiz {
  id: number;
  title: string;
  difficulty: Difficulty;
  questions: { id: number; type: QuestionType; statement: string; imageUrl: string | null; choices: StudentChoice[] }[];
}

// ----- Résultats -----
// [EXPLICATION] Résultat d'une tentative (note sur 20, bonnes réponses...), renvoyé par attempt-service.
export interface AttemptSummary { id: number; quizId: number; quizTitle: string; score: number; total: number; grade20: number; submittedAt: string; }
export interface CorrectedQuestion {
  questionId: number;
  statement: string;
  type: QuestionType;
  choices: StudentChoice[];
  chosenChoiceIds: number[];
  correctChoiceIds: number[];
  correct: boolean;
  explanation: string;
}
export interface AttemptResult { summary: AttemptSummary; questions: CorrectedQuestion[]; }

// ----- Tableau de bord (GraphQL) -----
export interface QuizStats {
  quizId: string;
  attemptCount: number;
  averageGrade20: number;
  bestGrade20: number;
  worstGrade20: number;
  distribution: { label: string; count: number }[];
  mostMissed: { questionId: string; statement: string; answered: number; missed: number; missRate: number }[];
}

// ----- Bulletins (enseignant, GraphQL) -----
export interface Grade { quizId: string; quizTitle: string; score: number; total: number; grade20: number; submittedAt: string; }
export interface StudentBulletin { studentId: string; average: number; quizCount: number; grades: Grade[]; }

// [EXPLICATION] Textes en français affichés à l'écran pour chaque valeur technique (ex. 'PUBLISHED' ->
// 'Publié').
export const QUESTION_TYPE_LABELS: Record<QuestionType, string> = {
  SINGLE_CHOICE: 'Une bonne réponse',
  MULTIPLE_CHOICE: 'Plusieurs bonnes réponses',
  TRUE_FALSE: 'Vrai / Faux',
};
export const ROLE_LABELS: Record<Role, string> = { STUDENT: 'Étudiant', TEACHER: 'Enseignant', ADMIN: 'Administrateur' };
export const DIFFICULTY_LABELS: Record<Difficulty, string> = { EASY: 'Facile', MEDIUM: 'Moyen', HARD: 'Difficile' };
export const STATUS_LABELS: Record<QuizStatus, string> = {
  GENERATING: 'Génération en cours',
  DRAFT: 'Brouillon à relire',
  PUBLISHED: 'Publié',
  FAILED: 'Échec',
};

/** Appréciation d'un bulletin selon la moyenne sur 20 (color = classe .chip : ok, info, warn, bad). */
// [EXPLICATION] Appréciation d'une moyenne sur 20 (Très bien, Bien...) et couleur de la pastille, pour les
// bulletins.
export function mention(average: number): { label: string; color: string } {
  if (average >= 16) return { label: 'Très bien', color: 'ok' };
  if (average >= 14) return { label: 'Bien', color: 'ok' };
  if (average >= 12) return { label: 'Assez bien', color: 'info' };
  if (average >= 10) return { label: 'Passable', color: 'warn' };
  return { label: 'Insuffisant', color: 'bad' };
}
