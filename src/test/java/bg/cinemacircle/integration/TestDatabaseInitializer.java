package bg.cinemacircle.integration;

import org.springframework.boot.test.util.TestPropertyValues;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;

// Tests never use the working database. They connect to the same server
// with the same user as config/secrets.yml, but the database name gets
// the suffix _test. Create it once:
// CREATE DATABASE cinemacircle_test OWNER cinemacircle_app ENCODING 'UTF8';
public class TestDatabaseInitializer
        implements ApplicationContextInitializer<ConfigurableApplicationContext> {

    @Override
    public void initialize(ConfigurableApplicationContext context) {
        String url = context.getEnvironment().getProperty("spring.datasource.url");
        if (url == null) {
            throw new IllegalStateException("spring.datasource.url is not set");
        }
        String testUrl = url.replaceFirst("/([^/?]+)(\\?.*)?$", "/$1_test$2");
        TestPropertyValues.of("spring.datasource.url=" + testUrl).applyTo(context);
    }
}
