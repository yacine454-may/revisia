package dev.revisia.ai.dto;

public enum Difficulty {
    EASY("facile : notions de base, définitions"),
    MEDIUM("moyen : compréhension et application"),
    HARD("difficile : analyse, cas pièges, raisonnement en plusieurs étapes");

    private final String description;

    Difficulty(String description) {
        this.description = description;
    }

    public String description() {
        return description;
    }
}
