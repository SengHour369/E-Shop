package com.example.eshop.ai;
import com.example.eshop.ai.controller.AiConversationRouting;
import com.example.eshop.ai.service.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
class AiSeedGuidanceRoutingTest {
 @Test void proceduralQuestionsPermitSeedBackedConversationButLiveStatusStillRequiresTools() {
  assertThat(AiConversationRouting.asksGuidance("QR ទូទាត់ផុតកំណត់ហើយ។ តើខ្ញុំគួរធ្វើដូចម្តេច?")).isTrue();
  assertThat(AiConversationRouting.asksGuidance("What should I do before trying an expired payment QR again?")).isTrue();
  for(String question:new String[]{"Has my payment been verified?","Show my latest order status", "តើស្ថានភាពទូទាត់របស់ខ្ញុំយ៉ាងដូចម្តេច?", "What should I do to see the current price?"})
   assertThat(AiConversationRouting.asksGuidance(question)).isFalse();
 }
 @Test void knowledgeAndVoiceGuidanceCanUseSeedWithoutFalselyApprovingIt() {
  var examples=mock(AiTrainingExampleService.class);
  var service=new AiKnowledgeService(null,new ObjectMapper(),null,null,false,"","",examples);
  org.springframework.test.util.ReflectionTestUtils.setField(service,"seedReferences",new AiSeedReferenceService(true,new io.micrometer.core.instrument.simple.SimpleMeterRegistry()));
  var result=service.retrieve("The payment QR for wireless headphones has expired.");
  assertThat(result.path("answer").asText()).contains("Do not pay the expired QR");
  assertThat(result.path("sourceVerified").asBoolean()).isFalse();
  assertThat(result.path("reviewStatus").asText()).isEqualTo("DRAFT");
  assertThat(result.path("sources").get(0).path("type").asText()).isEqualTo("synthetic_seed");
 }
}
