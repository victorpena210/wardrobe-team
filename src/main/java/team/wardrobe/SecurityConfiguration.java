package team.wardrobe;

import jakarta.servlet.DispatcherType;
import java.util.Set;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;

@Configuration
public class SecurityConfiguration {
    private static final Set<String> STAFF_PAGES = Set.of("/", "/intake", "/staff", "/staff/orders");

    @Bean
    SecurityFilterChain staffSecurity(HttpSecurity http) throws Exception {
        var cache = new HttpSessionRequestCache();
        cache.setRequestMatcher(request -> request.getDispatcherType() == DispatcherType.REQUEST
                && "GET".equals(request.getMethod())
                && STAFF_PAGES.contains(request.getServletPath()));

        return http.authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .anyRequest().authenticated())
                .requestCache(config -> config.requestCache(cache))
                .formLogin(form -> form.defaultSuccessUrl("/intake", false))
                .httpBasic(Customizer.withDefaults())
                .build();
    }
}
