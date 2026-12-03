package com.portfolio.qainference.dto.rag;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DocumentCitation {

    private String documentId;
    private String documentTitle;
    private int chunkIndex;
    private double score;
    private String excerpt;
}
