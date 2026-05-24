package net.aigrama.travel.reimburse.ai.services;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

@Service
public class PromptTemplateService {

    public String loadTemplate(String fileName) {
        String path = "ai/prompts/" + fileName;
        ClassPathResource resource = new ClassPathResource(path);

        try (InputStream inputStream = resource.getInputStream()) {
            return new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to load prompt template: " + path, ex);
        }
    }

    public String render(String fileName, Map<String, String> values) {
        String template = loadTemplate(fileName);
        String rendered = template;

        for (Map.Entry<String, String> entry : values.entrySet()) {
            String token = "{{" + entry.getKey() + "}}";
            rendered = rendered.replace(token, entry.getValue() == null ? "" : entry.getValue());
        }

        return rendered;
    }
}
