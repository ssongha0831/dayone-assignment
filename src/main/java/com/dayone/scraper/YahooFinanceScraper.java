package com.dayone.scraper;

import com.dayone.model.Company;
import com.dayone.model.Dividend;
import com.dayone.model.ScrapedResult;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.select.Elements;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@Component
public class YahooFinanceScraper implements Scraper {

    // 예: https://query2.finance.yahoo.com/v10/finance/quoteSummary/AAPL?modules=price
    private static final String SUMMARY_API =
            "https://query2.finance.yahoo.com/v10/finance/quoteSummary/%s?modules=price";
    private static final String SUMMARY_URL =
            "https://finance.yahoo.com/quote/%s?p=%s";
    private static final String UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Safari/537.36";

    @Override
    public ScrapedResult scrap(Company company) {
        ScrapedResult r = new ScrapedResult();
        r.setCompany(company);
        r.setDividends(new ArrayList<Dividend>());
        return r;
    }

    @Override
    public Company scrapCompanyByTicker(String ticker) {
        // 1) JSON API 먼저 시도 (429/레이아웃 변경에 강함)
        try {
            String api = String.format(SUMMARY_API, ticker);
            Document doc = Jsoup
                    .connect(api)
                    .ignoreContentType(true)
                    .header("User-Agent", UA)
                    .timeout(7000)
                    .get();

            String body = doc.body().text();
            String name = pickJsonValue(body, "\"longName\":\"");
            if (name == null) name = pickJsonValue(body, "\"shortName\":\"");

            if (name != null && !name.isBlank()) {
                return new Company(ticker, name);
            }
        } catch (IOException ignore) {

        }

        try {
            String url = String.format(SUMMARY_URL, ticker, ticker);
            Document doc = Jsoup
                    .connect(url)
                    .header("User-Agent", UA)
                    .timeout(7000)
                    .get();

            Elements h1s = doc.getElementsByTag("h1");
            if (!h1s.isEmpty()) {
                String h1 = h1s.first().text();         // 예: "AAPL - Apple Inc."
                String[] parts = h1.split(" - ", 2);    // 길이 체크!
                String name = parts.length >= 2 ? parts[1].trim() : h1.trim();
                if (!name.isBlank()) {
                    return new Company(ticker, name);
                }
            }
        } catch (IOException ignore) { }

        // 둘 다 실패하면 명확한 예외
        throw new IllegalArgumentException("Yahoo Finance에서 티커를 찾지 못했습니다: " + ticker);
    }

    private String pickJsonValue(String src, String keyWithQuotesAndColon) {
        int s = src.indexOf(keyWithQuotesAndColon);
        if (s < 0) return null;
        s += keyWithQuotesAndColon.length();
        int e = src.indexOf("\"", s);
        if (e < 0) return null;
        return src.substring(s, e);
    }
}
