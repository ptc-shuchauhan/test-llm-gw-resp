package com.example.demo;

import com.fasterxml.jackson.annotation.JsonClassDescription;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
@JsonClassDescription("Response with references and follow-up questions")
public class ChatResponseWithReferencesAndFollowUp {
    private String answer;
    private List<String> references;

    @JsonProperty("follow_up_questions")
    private List<String> followUpQuestions;
}
