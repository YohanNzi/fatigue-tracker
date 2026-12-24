package dev.ynzi.fatiguetracker.web;

import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Sert le front Angular (J5.4) empaqueté dans {@code classpath:/static/} par le profil
 * Maven {@code fullstack}, sur la même origine que l'API — un seul jar, une seule URL.
 * Les routes Angular sont gérées par {@link SpaResourceResolver}.
 */
@Configuration
public class SpaWebConfig implements WebMvcConfigurer {

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/**")
                .addResourceLocations("classpath:/static/")
                .resourceChain(true)
                .addResolver(new SpaResourceResolver(new ClassPathResource("/static/index.html")));
    }
}
