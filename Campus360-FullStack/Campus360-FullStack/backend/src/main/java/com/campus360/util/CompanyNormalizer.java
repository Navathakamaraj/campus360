package com.campus360.util;

import com.campus360.repository.CompanyAliasRepository;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Map;

@Component
public class CompanyNormalizer {

    private static final Map<String, String> DEFAULT_ALIASES = Map.of(
        "tcs", "tata consultancy services",
        "zoho corp", "zoho corporation",
        "l&t", "larsen and toubro"
    );

    private final CompanyAliasRepository aliasRepository;

    public CompanyNormalizer(CompanyAliasRepository aliasRepository) {
        this.aliasRepository = aliasRepository;
    }

    public String normalize(String name) {
        if (name == null) return "";
        String n = name.toLowerCase(Locale.ROOT).trim();
        n = n.replaceAll("[.,]", " ");
        n = n.replaceAll("\\b(pvt|private|ltd|limited|inc|llp)\\b", " ");
        n = n.replaceAll("\\s+", " ").trim();
        if (n.isEmpty()) return "";
        final String key = n;
        return aliasRepository.findByAliasIgnoreCase(key)
            .map(alias -> alias.getNormalizedName())
            .orElseGet(() -> DEFAULT_ALIASES.getOrDefault(key, key));
    }
}
