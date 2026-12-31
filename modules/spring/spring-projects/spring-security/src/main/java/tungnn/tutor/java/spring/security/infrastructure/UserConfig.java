package tungnn.tutor.java.spring.security.infrastructure;

import javax.sql.DataSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.provisioning.JdbcUserDetailsManager;
import org.springframework.security.provisioning.UserDetailsManager;

@Configuration
public class UserConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    @Profile("!jdbc")
    public UserDetailsManager inMemoryUsers(PasswordEncoder encoder) {
        return new InMemoryUserDetailsManager(user(encoder, "user", "USER"), user(encoder, "admin", "ADMIN"));
    }

    @Bean
    @Profile("jdbc")
    public UserDetailsManager jdbcUsers(PasswordEncoder encoder) {
        DataSource dataSource = new EmbeddedDatabaseBuilder()
                .setType(EmbeddedDatabaseType.H2)
                .addScript("org/springframework/security/core/userdetails/jdbc/users.ddl")
                .build();
        JdbcUserDetailsManager manager = new JdbcUserDetailsManager(dataSource);
        manager.createUser(user(encoder, "user", "USER"));
        manager.createUser(user(encoder, "admin", "ADMIN"));
        return manager;
    }

    private static UserDetails user(PasswordEncoder encoder, String name, String role) {
        return User.withUsername(name)
                .password(encoder.encode(name + "-password"))
                .roles(role)
                .build();
    }
}
