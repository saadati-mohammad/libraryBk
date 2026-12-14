
package ir.iau.library.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.PathMatchConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class ApiVersionConfig implements WebMvcConfigurer {
    @Override
    public void configurePathMatch(PathMatchConfigurer configurer) {
        // Support /api/v1/** as alias by controllers also mapped there in future.
        // Current controllers keep /api/**; versioning policy is documented in API docs.
    }
}
