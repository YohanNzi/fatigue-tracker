package dev.ynzi.fatiguetracker.web;

import org.springframework.core.io.Resource;
import org.springframework.web.servlet.resource.PathResourceResolver;

import java.io.IOException;

/**
 * Fallback SPA : une route Angular côté client (ex. {@code /aircraft/1} en accès direct
 * ou rechargement) n'existe pas côté serveur → on renvoie {@code index.html} pour laisser
 * le routeur Angular reprendre la main. Les chemins d'API/outillage ({@code /api},
 * {@code /actuator}, Swagger) et les assets manquants (chemin avec extension) ne sont
 * jamais réécrits : ils suivent leur traitement normal (contrôleur ou 404).
 * <p>
 * La recherche du fichier est laissée à {@link PathResourceResolver}, qui refuse une ressource
 * du classpath située hors du répertoire servi. C'est une seconde barrière : les chemins
 * contenant {@code ..} sont déjà rejetés avant d'arriver ici par {@code ResourceHttpRequestHandler}.
 */
class SpaResourceResolver extends PathResourceResolver {

    private final Resource index;

    SpaResourceResolver(Resource index) {
        this.index = index;
    }

    @Override
    protected Resource getResource(String resourcePath, Resource location) throws IOException {
        Resource requested = super.getResource(resourcePath, location);
        if (requested != null) {
            return requested;
        }
        if (isBackendPath(resourcePath) || resourcePath.contains(".")) {
            return null;
        }
        return index.exists() ? index : null;
    }

    private static boolean isBackendPath(String resourcePath) {
        return resourcePath.startsWith("api/") || resourcePath.startsWith("actuator")
                || resourcePath.startsWith("swagger-ui") || resourcePath.startsWith("v3/");
    }
}
