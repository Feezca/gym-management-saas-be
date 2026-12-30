package com.gym.exception;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

@ExtendWith(OutputCaptureExtension.class)
class GlobalExceptionHandlerTest {

    private static final String INTERNAL_DETAIL =
            "ERROR: relation \"gym_abc.members\" violates constraint \"members_email_key\"";

    @RestController
    static class FailingController {
        @GetMapping("/boom")
        void boom() {
            throw new IllegalStateException(INTERNAL_DETAIL);
        }
    }

    private final MockMvc mockMvc = MockMvcBuilders
            .standaloneSetup(new FailingController())
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();

    @Test
    void unexpectedErrorHidesDetailsAndLogsThemWithCorrelationId(CapturedOutput output) throws Exception {
        var response = mockMvc.perform(get("/boom")).andReturn().getResponse();
        String body = response.getContentAsString();

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR.value(), response.getStatus());
        assertFalse(body.contains("gym_abc"), body);
        assertFalse(body.contains("members_email_key"), body);

        Matcher id = Pattern.compile("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}").matcher(body);
        assertTrue(id.find(), body);
        assertTrue(output.getAll().contains(id.group()), "log must include the correlation id");
        assertTrue(output.getAll().contains(INTERNAL_DETAIL), "log must include the cause");
    }
}
