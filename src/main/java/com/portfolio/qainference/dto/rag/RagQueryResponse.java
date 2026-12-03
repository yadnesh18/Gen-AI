package com.portfolio.qainference.dto.rag;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RagQueryResponse {

    private String question;
    private String answer;
    private boolean grounded;
    private boolean informationAvailable;
    private List<DocumentCitation> citations;
}
