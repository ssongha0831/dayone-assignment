package com.dayone.service;

import com.dayone.exception.impl.NoCompanyException;
import com.dayone.model.Company;
import com.dayone.model.CompanyDto;
import com.dayone.model.ScrapedResult;
import com.dayone.persist.CompanyRepository;
import com.dayone.persist.DividendRepository;
import com.dayone.persist.entity.CompanyEntity;
import com.dayone.persist.entity.DividendEntity;
import com.dayone.scraper.Scraper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.Trie;
import org.apache.commons.collections4.trie.PatriciaTrie;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CompanyService {

    private final CompanyRepository companyRepository;
    private final DividendRepository dividendRepository;
    private final Scraper scraper;

    private final Trie<String, String> trie = new PatriciaTrie<>();

    public void addAutocompleteKeyword(String keyword) {
        if (StringUtils.hasText(keyword)) this.trie.put(keyword, keyword);
    }
    public void deleteAutocompleteKeyword(String keyword) {
        this.trie.remove(keyword);
    }

    public List<String> getCompanyNamesByKeyword(String keyword) {
        if (!StringUtils.hasText(keyword)) return Collections.emptyList();
        return companyRepository.findByNameStartingWithIgnoreCase(keyword, PageRequest.of(0, 10))
                .stream()
                .map(CompanyEntity::getName)
                .collect(Collectors.toList());
    }

    public Page<CompanyEntity> getAllCompany(final Pageable pageable) {
        return this.companyRepository.findAll(pageable);
    }

    public Company save(String ticker) {
        if (!StringUtils.hasText(ticker)) {
            throw new IllegalArgumentException("ticker is required");
        }
        ticker = ticker.trim();

        // 이미 존재하면 DTO로 반환
        var existing = companyRepository.findByTicker(ticker);
        if (existing.isPresent()) {
            CompanyEntity e = existing.get();
            return new Company(e.getTicker(), e.getName());
        }

        // 스크래핑: 티커 기반 회사 + 배당
        Company scrapedCompany = scraper.scrapCompanyByTicker(ticker);
        if (scrapedCompany == null) throw new NoCompanyException();

        ScrapedResult scrapedResult = scraper.scrap(scrapedCompany);

        // 저장
        CompanyEntity savedCompany = companyRepository.save(new CompanyEntity(scrapedCompany));
        List<DividendEntity> dividends = scrapedResult.getDividends().stream()
                .map(d -> new DividendEntity(savedCompany.getId(), d))
                .collect(Collectors.toList());
        dividendRepository.saveAll(dividends);

        // 자동완성에 이름 추가
        addAutocompleteKeyword(savedCompany.getName());

        // 컨트롤러가 기대하는 DTO 반환
        return new Company(savedCompany.getTicker(), savedCompany.getName());
    }

    public String deleteCompany(String ticker) {
        CompanyEntity company = companyRepository.findByTicker(ticker)
                .orElseThrow(NoCompanyException::new);

        dividendRepository.deleteAllByCompanyId(company.getId());
        companyRepository.delete(company);
        deleteAutocompleteKeyword(company.getName());
        return company.getName();
    }

    @Transactional(readOnly = true)
    public Page<CompanyDto> getCompanyList(Pageable pageable) {
        return companyRepository.findAll(pageable)
                .map(CompanyDto::from);
    }
}
