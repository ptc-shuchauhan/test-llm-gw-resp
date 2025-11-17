package com.example.demo;

import com.openai.client.OpenAIClientAsync;
import com.openai.models.Reasoning;
import com.openai.models.ReasoningEffort;
import com.openai.models.responses.EasyInputMessage;
import com.openai.models.responses.Response;
import com.openai.models.responses.ResponseCreateParams;
import com.openai.models.responses.ResponseIncludable;
import com.openai.models.responses.ResponseInputItem;
import com.openai.models.responses.StructuredResponse;
import com.openai.models.responses.StructuredResponseCreateParams;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@SpringBootTest
class DemoApplicationTests {

    @Autowired
    OpenAIClientFactory openAIClientFactory;

	@Test
	void contextLoads() throws ExecutionException, InterruptedException, TimeoutException {
        Optional<OpenAIClientAsync> openAIClientAsync = openAIClientFactory.get();

        ResponseInputItem hi = ResponseInputItem.ofEasyInputMessage(EasyInputMessage.builder()
                .role(EasyInputMessage.Role.DEVELOPER)
                .content("Hi")
                .type(EasyInputMessage.Type.MESSAGE)
                .build());

        ArrayList<ResponseInputItem> objects = new ArrayList<>();
        objects.add(hi);
        StructuredResponseCreateParams.Builder<ChatResponseWithReferencesAndFollowUp> chatResponseBuilder =
                createChatResponseBuilder(objects);

        StructuredResponseCreateParams<ChatResponseWithReferencesAndFollowUp> message = chatResponseBuilder.maxToolCalls(10)
                .include(List.of(ResponseIncludable.REASONING_ENCRYPTED_CONTENT))
                .reasoning(Reasoning.builder().effort(ReasoningEffort.LOW).build())
                .putAdditionalHeader("x-request-id", UUID.randomUUID().toString())
                .model("gpt-5-mini-v2025-08-07")
                .build();
        //        ResponseCreateParams.builder()
//                .text(ChatResponseWithReferencesAndFollowUp.class)
//                .parallelToolCalls(true)
//                .inputOfResponse(chatMessages);
//        ResponseCreateParams sayThisIsATest =
//                ResponseCreateParams.builder().model("gpt-5-mini-v2025-08-07").input("Say this is a test").build();
        OpenAIClientAsync llmGWClient = openAIClientAsync.get();

        CompletableFuture<StructuredResponse<ChatResponseWithReferencesAndFollowUp>>
                responseCompletableFuture = llmGWClient.responses().create(message);

        StructuredResponse<ChatResponseWithReferencesAndFollowUp> response = responseCompletableFuture.get(10, TimeUnit.SECONDS);

        System.out.println(response.toString());

    }

    private StructuredResponseCreateParams.Builder<ChatResponseWithReferencesAndFollowUp> createChatResponseBuilder(
            List<ResponseInputItem> chatMessages) {
        return ResponseCreateParams.builder()
                .text(ChatResponseWithReferencesAndFollowUp.class)
                .parallelToolCalls(true)
//                .addTool(ToolSearchDocuments.class)
//                .addTool(ToolGetDocument.class)
                .inputOfResponse(chatMessages);
    }
}
