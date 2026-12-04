package com.example.eshop.ai;

import com.example.eshop.ai.dto.AiResponse;
import com.example.eshop.ai.enums.*;
import com.example.eshop.ai.service.AiChatPresenter;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class AdminReadPresentationTest {
    @Test void serviceNamesAndActualStatusAppearInAnswer() throws Exception {
        var data = new ObjectMapper().readTree("[{\"name\":\"catalog-service\",\"status\":\"DOWN\",\"description\":\"Catalog\",\"detail\":\"Health probe HTTP 503\"}]");
        var result = new AiResponse(null, "request", "trace", AiIntent.ADMIN_SERVICE_STATUS, AiExecutionStatus.SUCCESS, "OK", null, data);
        var response = new AiChatPresenter().present(null, true, "en", result);
        assertThat(response.toString()).contains("catalog-service: DOWN", "HTTP 503");
    }
}
