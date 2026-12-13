package dev.revisia.quiz.seed;

import dev.revisia.quiz.domain.Choice;
import dev.revisia.quiz.domain.Difficulty;
import dev.revisia.quiz.domain.Question;
import dev.revisia.quiz.domain.Quiz;
import dev.revisia.quiz.domain.QuizStatus;
import dev.revisia.quiz.repository.QuizRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Données de test : un quiz PUBLIÉ par cours de démo (cours 1..6 de course-service), plus un BROUILLON
 * « proposé par l'IA » pour montrer la relecture. Le 1er élément de chaque liste de réponses est la bonne
 * réponse ; elle est replacée à la position {@code correct}.
 */
// [EXPLICATION] Quiz de DÉMO créés au premier démarrage, sur les 6 cours de démo de course-service (ids 1 à
// 6).
@Component
public class QuizSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(QuizSeeder.class);

    record Q(String statement, String explanation, int correct, String... answers) {
    }

    record DemoQuiz(long courseId, long teacherId, String title, Difficulty difficulty, QuizStatus status, List<Q> questions) {
    }

    static final List<DemoQuiz> QUIZZES = List.of(
            new DemoQuiz(1, 1, "Quiz – La photosynthèse", Difficulty.EASY, QuizStatus.PUBLISHED, List.of(
                    new Q("Dans quel organite se déroule la photosynthèse ?", "La photosynthèse a lieu dans les chloroplastes des cellules des feuilles.", 1,
                            "Le chloroplaste", "La mitochondrie", "Le noyau", "Le ribosome"),
                    new Q("Quel gaz la plante rejette-t-elle lors de la photosynthèse ?", "La photolyse de l'eau pendant la phase claire libère du dioxygène.", 2,
                            "Le dioxygène (O2)", "Le dioxyde de carbone (CO2)", "L'azote (N2)", "Le méthane (CH4)"),
                    new Q("Quel pigment capte l'énergie lumineuse ?", "La chlorophylle absorbe surtout le bleu et le rouge.", 0,
                            "La chlorophylle", "La mélanine", "L'hémoglobine", "La kératine"),
                    new Q("Où se déroule le cycle de Calvin ?", "Le cycle de Calvin (phase sombre) se déroule dans le stroma.", 3,
                            "Dans le stroma", "Dans les thylakoïdes", "Dans les racines", "Dans les stomates"),
                    new Q("Quelle enzyme fixe le CO2 dans le cycle de Calvin ?", "La RuBisCO fixe le CO2 atmosphérique.", 1,
                            "La RuBisCO", "L'amylase", "La pepsine", "L'ATP synthase"))),
            new DemoQuiz(2, 1, "Quiz – Le système solaire", Difficulty.MEDIUM, QuizStatus.PUBLISHED, List.of(
                    new Q("Quelle est la plus grande planète du système solaire ?", "Jupiter est la plus grande des huit planètes.", 2,
                            "Jupiter", "Saturne", "Neptune", "La Terre"),
                    new Q("Pourquoi Vénus est-elle la planète la plus chaude ?", "Son atmosphère très dense provoque un effet de serre intense.", 0,
                            "À cause d'un effet de serre intense", "Parce qu'elle est la plus proche du Soleil", "À cause de ses volcans actifs", "Parce qu'elle tourne très vite"),
                    new Q("Depuis 2006, Pluton est classée comme…", "L'Union astronomique internationale l'a reclassée planète naine en 2006.", 3,
                            "une planète naine", "une planète tellurique", "un astéroïde", "une comète"),
                    new Q("Combien de temps met la lumière du Soleil pour atteindre la Terre ?", "Environ 8 minutes pour 150 millions de km.", 1,
                            "Environ 8 minutes", "Environ 8 secondes", "Environ 1 heure", "Environ 1 jour"),
                    new Q("Où se trouve la ceinture d'astéroïdes ?", "Elle se situe entre les orbites de Mars et de Jupiter.", 2,
                            "Entre Mars et Jupiter", "Entre la Terre et Mars", "Au-delà de Neptune", "Entre Vénus et la Terre"))),
            new DemoQuiz(3, 2, "Quiz – La Révolution française", Difficulty.MEDIUM, QuizStatus.PUBLISHED, List.of(
                    new Q("Quel événement a lieu le 14 juillet 1789 ?", "Le peuple de Paris prend la Bastille, symbole de l'arbitraire royal.", 0,
                            "La prise de la Bastille", "Le serment du Jeu de paume", "L'exécution de Louis XVI", "L'abolition des privilèges"),
                    new Q("Que jurent les députés lors du serment du Jeu de paume ?", "De ne pas se séparer avant d'avoir donné une constitution à la France.", 2,
                            "De donner une constitution à la France", "De renverser le roi", "D'abolir l'esclavage", "De déclarer la guerre à l'Autriche"),
                    new Q("Quand la Déclaration des droits de l'homme et du citoyen est-elle adoptée ?", "Elle est adoptée le 26 août 1789.", 1,
                            "Le 26 août 1789", "Le 4 août 1789", "Le 21 septembre 1792", "Le 14 juillet 1790"),
                    new Q("Qui domine la période de la Terreur ?", "Robespierre et le Comité de salut public, jusqu'en juillet 1794.", 3,
                            "Robespierre et le Comité de salut public", "Napoléon Bonaparte", "Louis XVI", "Le Directoire"),
                    new Q("Quel événement met fin à la Révolution en 1799 ?", "Le coup d'État du 18 brumaire an VIII mené par Bonaparte.", 0,
                            "Le coup d'État du 18 brumaire", "La fuite à Varennes", "La prise des Tuileries", "La bataille de Valmy"))),
            new DemoQuiz(4, 2, "Quiz – Équations du second degré", Difficulty.HARD, QuizStatus.PUBLISHED, List.of(
                    new Q("Quelle est la formule du discriminant de ax² + bx + c = 0 ?", "Delta = b² - 4ac.", 1,
                            "b² - 4ac", "b² + 4ac", "4ac - b²", "b - 4ac"),
                    new Q("Si delta < 0, combien l'équation a-t-elle de solutions réelles ?", "Aucune solution réelle quand le discriminant est négatif.", 3,
                            "Aucune", "Une", "Deux", "Une infinité"),
                    new Q("Quelles sont les solutions de x² - 5x + 6 = 0 ?", "Delta = 1, donc x1 = 2 et x2 = 3.", 0,
                            "2 et 3", "-2 et -3", "1 et 6", "Aucune solution"),
                    new Q("Si delta = 0, la solution double vaut…", "x0 = -b / 2a.", 2,
                            "-b / 2a", "b / 2a", "-b / a", "c / a"),
                    new Q("Si a < 0, la parabole est tournée…", "Vers le bas quand a est négatif.", 1,
                            "vers le bas", "vers le haut", "vers la droite", "cela dépend de c"))),
            new DemoQuiz(5, 3, "Quiz – Les réseaux informatiques", Difficulty.MEDIUM, QuizStatus.PUBLISHED, List.of(
                    new Q("Sur combien de bits est codée une adresse IPv4 ?", "IPv4 : 32 bits (4 octets) ; IPv6 : 128 bits.", 0,
                            "32 bits", "64 bits", "128 bits", "16 bits"),
                    new Q("Quel protocole de transport est orienté connexion et fiable ?", "TCP établit une connexion et retransmet les segments perdus.", 2,
                            "TCP", "UDP", "IP", "DNS"),
                    new Q("À quoi sert le DNS ?", "Il traduit les noms de domaine en adresses IP.", 1,
                            "Traduire un nom de domaine en adresse IP", "Attribuer automatiquement une adresse IP", "Chiffrer les échanges Web", "Relier deux réseaux différents"),
                    new Q("Quel port utilise HTTPS par défaut ?", "HTTP utilise le port 80 et HTTPS le port 443.", 3,
                            "443", "80", "21", "8080"),
                    new Q("Quel équipement relie des réseaux différents ?", "Le routeur choisit le chemin des paquets entre réseaux.", 0,
                            "Le routeur", "Le commutateur (switch)", "La carte réseau", "Le câble Ethernet"))),
            new DemoQuiz(6, 3, "Quiz – Programmation orientée objet", Difficulty.EASY, QuizStatus.PUBLISHED, List.of(
                    new Q("Comment appelle-t-on un objet créé à partir d'une classe ?", "Un objet est une instance de sa classe.", 2,
                            "Une instance", "Une interface", "Un attribut", "Un package"),
                    new Q("Quel principe consiste à cacher l'état interne d'un objet ?", "L'encapsulation : attributs privés, accès par des méthodes.", 0,
                            "L'encapsulation", "L'héritage", "Le polymorphisme", "La surcharge"),
                    new Q("Quel mot-clé Java permet d'hériter d'une classe ?", "extends pour l'héritage, implements pour une interface.", 1,
                            "extends", "implements", "inherits", "super"),
                    new Q("Combien de classes une classe Java peut-elle étendre ?", "Une seule : l'héritage multiple de classes n'existe pas en Java.", 3,
                            "Une seule", "Deux", "Autant qu'elle veut", "Aucune"),
                    new Q("Peut-on instancier directement une classe abstraite ?", "Non : il faut instancier une classe fille concrète.", 0,
                            "Non", "Oui, toujours", "Oui, si elle n'a pas de constructeur", "Oui, avec le mot-clé new abstract"))),
            new DemoQuiz(1, 1, "Quiz – La photosynthèse (niveau avancé)", Difficulty.HARD, QuizStatus.DRAFT, List.of(
                    new Q("Quels produits de la phase claire sont utilisés par le cycle de Calvin ?", "L'ATP et le NADPH produits dans les thylakoïdes alimentent le cycle de Calvin.", 0,
                            "L'ATP et le NADPH", "Le glucose et l'O2", "Le CO2 et l'eau", "La chlorophylle et la RuBisCO"),
                    new Q("Quelles couleurs de lumière la chlorophylle absorbe-t-elle surtout ?", "Le bleu et le rouge ; le vert est réfléchi.", 1,
                            "Le bleu et le rouge", "Le vert uniquement", "Le jaune et l'orange", "L'infrarouge"),
                    new Q("Par où le CO2 entre-t-il dans la feuille ?", "Le CO2 entre par les stomates.", 2,
                            "Par les stomates", "Par les racines", "Par la tige", "Par les chloroplastes"),
                    new Q("Lequel n'est PAS un facteur limitant de la photosynthèse ?", "Les facteurs limitants sont la lumière, le CO2 et la température.", 3,
                            "La couleur du pot", "L'intensité lumineuse", "La concentration en CO2", "La température"))));

    private final QuizRepository quizzes;

    public QuizSeeder(QuizRepository quizzes) {
        this.quizzes = quizzes;
    }

    @Override
    @Transactional
    // [EXPLICATION] Exécuté au démarrage ; ne fait rien si la table contient déjà des quiz.
    public void run(ApplicationArguments args) {
        if (quizzes.count() > 0) return;
        Instant now = Instant.now();
        int i = 0;
        for (DemoQuiz demo : QUIZZES) {
            Quiz quiz = new Quiz(demo.courseId(), demo.teacherId(), demo.title(), demo.difficulty(), demo.questions().size());
            for (Q q : demo.questions()) {
                Question question = new Question(q.statement(), q.explanation(), true);
                question.replaceChoices(choices(q));
                quiz.addQuestion(question);
            }
            quiz.setStatus(demo.status());
            if (demo.status() == QuizStatus.PUBLISHED) quiz.setPublishedAt(now.minus(20 - 2L * i++, ChronoUnit.DAYS));
            quizzes.save(quiz);
        }
        log.info("Données de test : {} quiz créés (dont 1 brouillon à relire)", QUIZZES.size());
    }

    /** answers[0] est la bonne réponse ; on la place à l'index q.correct(). */
    static List<Choice> choices(Q q) {
        String[] ordered = new String[q.answers().length];
        int wrong = 1;
        for (int pos = 0; pos < ordered.length; pos++) {
            ordered[pos] = pos == q.correct() ? q.answers()[0] : q.answers()[wrong++];
        }
        return java.util.stream.IntStream.range(0, ordered.length)
                .mapToObj(pos -> new Choice(ordered[pos], pos == q.correct()))
                .toList();
    }
}
