package com.portfolio.qainference.dto.pipeline;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Stage 3 (Figure 7.3): Entity extraction output (Asset Class, Market Cap, etc.).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Entity extraction stage output")
public class ExtractedEntities {

    @Schema(example = "Equity")
    private String assetClass;

    @Schema(example = "Large Cap")
    private String marketCap;

    @Schema(description = "Structured list of extracted entities")
    private List<ExtractedItem> entities;
}
