package com.example.demo;

import com.fasterxml.jackson.annotation.JsonClassDescription;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@JsonClassDescription(
        "Fetch whole content of a single document. The document is identified by \"id\" - its unique identifier.")
public class ToolGetDocument {
    @JsonPropertyDescription("The id is the unique identifier of the document.")
    private String id;
}
