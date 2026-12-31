package io.github.fjgtalampas.dasurvia.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.ProblemDetail;

class ApiErrorsTest {

    @Test
    void anUnexpectedErrorTellsTheVisitorNothingAboutItself() {
        var answer = new ApiErrors().unexpected(new IllegalStateException("private words"));

        assertThat(answer.getStatusCode().value()).isEqualTo(500);
        assertThat(answer.getBody()).isInstanceOfSatisfying(ProblemDetail.class, problem -> {
            assertThat(problem.getDetail()).isEqualTo("Something went wrong on the server.");
            assertThat(problem.getProperties()).isEqualTo(Map.of("code", "internal_error"));
        });
    }
}
