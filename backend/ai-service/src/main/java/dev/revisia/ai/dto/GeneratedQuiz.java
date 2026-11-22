package dev.revisia.ai.dto;

import java.util.List;

public record GeneratedQuiz(String title, List<GeneratedQuestion> questions) {
}
