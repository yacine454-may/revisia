package dev.revisia.quiz.client;

import dev.revisia.common.error.ApiException;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** REST interne vers course-service (/internal/** : non exposé par la gateway). */
// [EXPLICATION] CLIENT vers COURSE-SERVICE : récupère le texte du PDF d'un cours (GET
// /internal/courses/{id}/text).
@Component
public class CourseClient {

    public record CourseText(Long id, Long teacherId, String title, String text) {
    }

    private final RestClient http;

    public CourseClient(RestClient.Builder loadBalancedBuilder) {
        this.http = loadBalancedBuilder.baseUrl("http://course-service").build();
    }

    public CourseText courseText(long courseId) {
        try {
            return http.get().uri("/internal/courses/{id}/text", courseId).retrieve().body(CourseText.class);
        } catch (HttpClientErrorException.NotFound e) {
            throw ApiException.notFound("Cours introuvable.");
        // [EXPLICATION] PANNE : course-service arrêté → erreur 503 claire (« service des cours indisponible
        // »).
        } catch (RestClientException e) {
            throw new ApiException(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE,
                    "Le service des cours est indisponible. Réessayez dans un instant.");
        }
    }
}
