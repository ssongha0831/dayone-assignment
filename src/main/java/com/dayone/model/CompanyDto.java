package com.dayone.model;

import com.dayone.persist.entity.CompanyEntity;
import lombok.*;

@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@Builder
public class CompanyDto {
    private Long id;
    private String ticker;
    private String name;

    public static CompanyDto from(CompanyEntity e) {
        return CompanyDto.builder()
                .id(e.getId())
                .ticker(e.getTicker())
                .name(e.getName())
                .build();
    }
}
