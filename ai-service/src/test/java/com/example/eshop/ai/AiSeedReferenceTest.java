package com.example.eshop.ai;

import com.example.eshop.ai.service.AiSeedReferenceService;
import com.example.eshop.ai.seed.AiTrainingSeedData;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class AiSeedReferenceTest {
    @Test void seedSearchFindsEnglishAndKhmerGuidanceWithoutDatabaseOrArchive() {
        var metrics=new SimpleMeterRegistry(); var service=new AiSeedReferenceService(true,metrics);
        for(String question:new String[]{"The payment QR for wireless headphones has expired.","QR ទូទាត់សម្រាប់ កាសឥតខ្សែ ផុតកំណត់ហើយ។"}) {
            var found=service.retrieve(question,"en");
            assertThat(found).isNotEmpty().hasSizeLessThanOrEqualTo(3);
            assertThat(found.get(0).get("response")).contains(question.startsWith("QR")?"កុំបង់ប្រាក់":"Do not pay the expired QR");
            assertThat(found).allSatisfy(row->assertThat(row.get("source")).isEqualTo("synthetic_seed"));
        }
        assertThat(metrics.counter("ai.seed.references.queries").count()).isEqualTo(2);
    }
    @Test void disabledBlankAndUnrelatedQuestionsReturnNoExamples() {
        var service=new AiSeedReferenceService(true,new SimpleMeterRegistry());
        assertThat(new AiSeedReferenceService(false,new SimpleMeterRegistry()).retrieve("payment","en")).isEmpty();
        assertThat(service.retrieve(" ","en")).isEmpty();
        assertThat(service.retrieve("astrophysical nucleosynthesis quasars","en")).isEmpty();
    }
    @Test void canonicalIndexCoversEveryExpandedResponseWithoutDuplicatingStyles() {
        var canonical=AiTrainingSeedData.referenceExamples();
        assertThat(canonical.size()).isLessThan(AiTrainingSeedData.SIZE);
        var answers=canonical.stream().map(AiTrainingSeedData.Example::response).collect(java.util.stream.Collectors.toSet());
        for(int index:new int[]{0,1,99_999,9_999_999,10_000_000,99_999_999})
            assertThat(answers).contains(AiTrainingSeedData.exampleAt(index).response());
    }
}
