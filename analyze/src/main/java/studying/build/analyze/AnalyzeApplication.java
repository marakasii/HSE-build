package studying.build.analyze;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;
import studying.build.contracts.http.ApiErrorAdvice;

@SpringBootApplication
@Import(ApiErrorAdvice.class)
public class AnalyzeApplication {
    public static void main(String[] args) {
        SpringApplication.run(AnalyzeApplication.class, args);
    }
}
