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
        "Searches documents. Best suited for queries expressed in natural language as opposed to keywords. Improves precision of search results by re-ranking the top search results using a ranking model trained on the Web corpus.\n\n"
                + "Returns a list of document chunks relevant to the query. If no relevant documents are found, the returned list will be empty.\n\n"
                + "Each chunk consist of id and content text. The id is the unique identifier of the document. The content is the text of the document chunk. The id should be cited in the answer references field if the content information was used to produce the answer. The id can be used to retrieve\n"
                + "the full document later.")
public class ToolSearchDocuments {
    @JsonPropertyDescription("Search query")
    private String query;
}
