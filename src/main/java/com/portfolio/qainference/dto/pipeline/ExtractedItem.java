package com.portfolio.qainference.dto.pipeline;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Key-value item representing an extracted entity or filter with its matched surface text.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Extracted entity or filter attribute")
public class ExtractedItem {

    @Schema(example = "Asset Class")
    private String name;

    @Schema(example = "Equity")
    private String value;

    @Schema(example = "equity")
    private String rawMatch;
}
