package dev.revisia.ai.dto;

import java.util.List;

// [EXPLICATION] Le quiz produit par l'IA : un titre et la liste des questions (renvoyé à quiz-service).
public record GeneratedQuiz(String title, List<GeneratedQuestion> questions) {
}
