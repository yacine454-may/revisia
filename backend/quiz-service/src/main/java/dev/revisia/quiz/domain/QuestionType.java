package dev.revisia.quiz.domain;

/** Type de question. Les règles de chaque type sont dans QuestionRules. */
// [EXPLICATION] Les 3 types de question : une bonne réponse, plusieurs bonnes réponses, Vrai/Faux.
public enum QuestionType {
    /** QCM à une seule bonne réponse (2 à 6 réponses). C'est le type produit par l'IA. */
    SINGLE_CHOICE,
    /** Plusieurs bonnes réponses possibles (2 à 6 réponses, au moins une correcte) : il faut cocher exactement les bonnes. */
    MULTIPLE_CHOICE,
    /** Vrai / Faux : exactement 2 réponses, une seule correcte. */
    TRUE_FALSE
}
