package dev.revisia.ai.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Propriétés {@code revisia.ai.*} (config-repo/ai-service.yml). */
// [EXPLICATION] Lit les réglages revisia.ai.* de config-repo/ai-service.yml (ex. max-input-chars = 30000).
@ConfigurationProperties(prefix = "revisia.ai")
public record AiProperties(@DefaultValue("30000") int maxInputChars) {
}
