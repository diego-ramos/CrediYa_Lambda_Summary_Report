package com.crediya.aws.lambda;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.SQSEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import software.amazon.awssdk.services.ses.SesClient;
import software.amazon.awssdk.services.ses.model.SendEmailRequest;

import java.util.List;

public class SqsToSesHandler implements RequestHandler<SQSEvent, Void> {

    private static final String FROM_ADDRESS = "diegoramosp@gmail.com";
    private static final String SUBJECT_TEMPLATE = "Applications Daily Summary";

    private static final String HTML_BODY_TEMPLATE = """
    <h2>Daily Summary Report</h2>
    <table border='1' cellspacing='0' cellpadding='6'>
      <tr>
        <th>Key</th>
        <th>Value</th>
      </tr>
      %s
    </table>
    """;

    private static final String TEXT_BODY_TEMPLATE = """
    Daily Summary Report
    %s
    """;

    private final ObjectMapper mapper = new ObjectMapper();
    private final SesClient sesClient = SesClient.builder().build();

    @Override
    public Void handleRequest(SQSEvent event, Context context) {
        event.getRecords().forEach(sqsMessage -> {
            try {
                // Parsear el mensaje de SQS a SummaryMessage
                context.getLogger().log("JSON Received: " + sqsMessage.getBody());
                SummaryMessage summaryMessage = mapper.readValue(sqsMessage.getBody(), SummaryMessage.class);

                context.getLogger().log("Recipients: " + summaryMessage.recipients());
                // Construir filas de tabla (HTML y texto)
                String htmlRows = buildTotalsHtml(summaryMessage.totalList());
                String textRows = buildTotalsText(summaryMessage.totalList());

                String htmlBody = String.format(HTML_BODY_TEMPLATE, htmlRows);
                String textBody = String.format(TEXT_BODY_TEMPLATE, textRows);

                // Enviar a todos los recipients
                for (String recipient : summaryMessage.recipients()) {
                    try {
                        context.getLogger().log("Sending summary report to " + recipient);
                        sendEmail(recipient, SUBJECT_TEMPLATE, htmlBody, textBody);
                        context.getLogger().log("Sent summary report to " + recipient);
                    }catch (Exception e) {
                        context.getLogger().log("Error parsing or sending email: " + e.getMessage());
                    }

                }

            } catch (Exception e) {
                context.getLogger().log("Error parsing or sending email: " + e.getMessage());
            }
        });

        return null;
    }


    private void sendEmail(String to, String subject, String htmlBody, String textBody) {
        SendEmailRequest emailRequest = SendEmailRequest.builder()
                .destination(d -> d.toAddresses(to))
                .message(m -> m
                        .subject(s -> s.data(subject))
                        .body(b -> b
                                .html(h -> h.data(htmlBody))
                                .text(t -> t.data(textBody))
                        )
                )
                .source(FROM_ADDRESS) // must be a verified sender in SES
                .build();

        sesClient.sendEmail(emailRequest);
    }

    private String buildTotalsHtml(List<Total> totals) {
        if (totals == null || totals.isEmpty()) {
            return "<tr><td colspan='2' style='text-align:center;'>No totals available</td></tr>";
        }

        StringBuilder sb = new StringBuilder();
        for (Total t : totals) {
            sb.append("<tr>")
                    .append("<td>").append(t.totalKey()).append("</td>")
                    .append("<td>").append(t.totalValue()).append("</td>")
                    .append("</tr>");
        }
        return sb.toString();
    }

    private String buildTotalsText(List<Total> totals) {
        if (totals == null || totals.isEmpty()) {
            return "No totals available";
        }

        StringBuilder sb = new StringBuilder();
        for (Total t : totals) {
            sb.append(String.format("%s: %s%n", t.totalKey(), t.totalValue()));
        }
        return sb.toString();
    }

}

