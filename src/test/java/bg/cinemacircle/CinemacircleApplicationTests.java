package bg.cinemacircle;

import bg.cinemacircle.integration.TestDatabaseInitializer;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ContextConfiguration;

@SpringBootTest
@ContextConfiguration(initializers = TestDatabaseInitializer.class)
class CinemacircleApplicationTests {

	@Test
	void contextLoads() {
	}

}
