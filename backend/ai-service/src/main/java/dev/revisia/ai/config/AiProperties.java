package dev.revisia.ai.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Propriétés {@code revisia.ai.*} (config-repo/ai-service.yml). */
@ConfigurationProperties(prefix = "revisia.ai")
public record AiProperties(@DefaultValue("30000") int maxInputChars) {
}
