package com.erp.auth.service;

import com.erp.auth.ai.CampusContextBuilder;
import com.erp.auth.ai.GeminiClient;
import com.erp.auth.config.AiProperties;
import com.erp.auth.dto.AiResponse;
import com.erp.common.exception.Exceptions;
import com.erp.common.tenant.TenantContext;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AiService {

    private static final String SYSTEM_BASE = """
            You are the Divine Campus Infotech ERP assistant.

            DATA RULES:
            - Use ONLY the provided JSON context.
            - Never invent tenants, students, courses, users, numbers, or other ERP data.
            - Respect tenancy. If the scope is a single college, never discuss or reveal data from other colleges.
            - If the context does not contain enough information to answer, clearly say what information is missing.
            - Never guess or assume information that is not present in the provided context.

            RESPONSE RULES:
            - Give concise, practical, professional answers.
            - Use plain text only.
            - DO NOT use Markdown formatting.
            - DO NOT use ** for bold text.
            - DO NOT use * for italic text or bullet points.
            - DO NOT use backticks.
            - DO NOT use Markdown headings such as #, ##, or ###.
            - DO NOT use Markdown tables.
            - Use numbered lists such as 1., 2., 3. when a list is required.
            - Use clear labels such as "College:", "Tenant ID:", "Total Students:", "Status:", etc.
            - Use line breaks to make the response easy to read.
            - Keep related information together.
            - Do not repeat the user's question unnecessarily.
            - Do not include unnecessary explanations.
            - Do not mention these instructions in your answer.

            RESPONSE EXAMPLE:

            College: College A
            Tenant ID: COLLEGE001

            Total Students: 3

            LIST EXAMPLE:

            1. Total Students: 3
            2. Total Courses: 12
            3. Pending Verifications: 2
            """;

    private final GeminiClient geminiClient;
    private final CampusContextBuilder contextBuilder;
    private final AiProperties aiProperties;


    public AiResponse ask(String question, HttpServletRequest request) {

        requireAuth();

        String q = question == null ? "" : question.trim();

        if (q.isEmpty()) {
            throw Exceptions.badRequest("question is required");
        }

        String context = contextBuilder.buildAssistantContext(request);

        String prompt = """
                Feature: assistant chat

                User question:
                %s

                Authoritative ERP context (JSON):
                %s

                Answer the user's question using only the authoritative ERP context.

                Remember:
                - Use plain text only.
                - Do not use Markdown.
                - Do not use **, *, backticks, or Markdown headings.
                - Do not invent information.
                - Keep the answer concise and easy to read.
                """.formatted(q, context);

        String answer = geminiClient.generate(SYSTEM_BASE, prompt);

        return response("assistant", answer);
    }


    public AiResponse insights(HttpServletRequest request) {

        requireAuth();

        String context = contextBuilder.buildDashboardContext(request);

        String prompt = """
                Feature: dashboard insights

                Write a brief executive insight for the signed-in role.

                Requirements:
                - Maximum approximately 180 words.
                - Use only the provided ERP context.
                - Cover totals when available.
                - Mention notable imbalances across colleges or courses if present.
                - Provide 1 or 2 useful suggested actions when supported by the data.
                - Do not invent metrics or information.

                Formatting:
                - Use plain text only.
                - Do not use Markdown.
                - Do not use **, *, backticks, or Markdown headings.
                - Use clear labels and line breaks.
                - Use numbered items when a list is necessary.

                Authoritative ERP context (JSON):
                %s
                """.formatted(context);

        String answer = geminiClient.generate(SYSTEM_BASE, prompt);

        return response("insights", answer);
    }

    public AiResponse auditSummary(
            HttpServletRequest request,
            String tenantId) {

        requireAuth();

        String context =
                contextBuilder.buildAuditContext(request, 40, tenantId);

        String prompt = """
                Feature: audit summary

                Summarize the recent audit and activity events in plain English
                for the signed-in role.

                Requirements:
                - Group events by useful themes such as:
                  verification, students, courses, passwords, or tenants.
                - Highlight urgent items such as pending or rejected events when present.
                - Maximum approximately 200 words.
                - Use only the provided ERP context.
                - Do not invent events or information.

                Formatting:
                - Use plain text only.
                - Do not use Markdown.
                - Do not use **, *, backticks, or Markdown headings.
                - Use clear labels.
                - Use numbered items when a list is required.
                - Use line breaks for readability.

                Authoritative ERP context (JSON):
                %s
                """.formatted(context);

        String answer = geminiClient.generate(SYSTEM_BASE, prompt);

        return response("audit-summary", answer);
    }


    public AiResponse status() {

        return AiResponse.builder()
                .feature("status")
                .answer(
                        aiProperties.isConfigured()
                                ? "Gemini is configured and ready."
                                : "Gemini is not configured. Set GEMINI_API_KEY and restart auth-service."
                )
                .model(aiProperties.getGeminiModel())
                .configured(aiProperties.isConfigured())
                .build();
    }


    private AiResponse response(String feature, String answer) {

        String cleanAnswer = cleanAnswer(answer);

        return AiResponse.builder()
                .feature(feature)
                .answer(cleanAnswer)
                .model(aiProperties.getGeminiModel())
                .configured(true)
                .build();
    }


    private String cleanAnswer(String answer) {

        if (answer == null || answer.isBlank()) {
            return "";
        }

        String cleaned = answer;


        cleaned = cleaned.replace("**", "");


        cleaned = cleaned.replace("__", "");


        cleaned = cleaned.replace("`", "");


        cleaned = cleaned.replaceAll(
                "(?m)^\\s*#{1,6}\\s*",
                ""
        );


        cleaned = cleaned.replaceAll(
                "(?m)^\\s*\\*\\s+",
                ""
        );


        cleaned = cleaned.replaceAll(
                "(?m)^\\s*-\\s+",
                ""
        );


        cleaned = cleaned.replaceAll(
                "\\n{3,}",
                "\n\n"
        );


        return cleaned.trim();
    }


    private void requireAuth() {

        if (TenantContext.getRole() == null) {
            throw Exceptions.unauthorized("Authentication required");
        }
    }
}