package com.portfolio.qainference.dto.insights;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InsightObservation {

    private String category;
    private String severity;
    private String title;
    private String factualDetail;
}
