package com.meetmind.meeting;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;

@Service
public class MeetingExportService {
    private final MeetingDetailsService detailsService;

    public MeetingExportService(MeetingDetailsService detailsService) {
        this.detailsService = detailsService;
    }

    public ExportFile exportText(Long userId, Long meetingId) {
        var meeting = detailsService.details(userId, meetingId);
        return new ExportFile(filename(meeting.title(), "txt"), "text/plain; charset=utf-8",
                textContent(meeting).getBytes(StandardCharsets.UTF_8));
    }

    public ExportFile exportPdf(Long userId, Long meetingId) {
        var meeting = detailsService.details(userId, meetingId);
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            Document document = new Document(PageSize.LETTER, 52, 52, 48, 48);
            PdfWriter.getInstance(document, bytes);
            document.open();
            Font title = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 19);
            Font heading = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11);
            Font body = FontFactory.getFont(FontFactory.HELVETICA, 9);
            document.add(new Paragraph(meeting.title(), title));
            document.add(new Paragraph(meeting.originalFilename() + "  |  " + meeting.status().toLowerCase(), body));
            document.add(new Paragraph(" "));
            addSection(document, "Executive summary", meeting.executiveSummary(), heading, body);
            addSection(document, "Detailed notes", meeting.detailedSummary(), heading, body);
            addList(document, "Key discussion points", meeting.keyPoints(), heading, body);
            addList(document, "Decisions", meeting.decisions(), heading, body);
            addList(document, "Takeaways", meeting.takeaways(), heading, body);
            if (meeting.transcript() != null) addSection(document, "Transcript", meeting.transcript().fullText(), heading, body);
            if (!meeting.actionItems().isEmpty()) {
                document.add(new Paragraph("Action items", heading));
                for (var item : meeting.actionItems()) {
                    String line = (item.completed() ? "[x] " : "[ ] ") + item.description();
                    if (item.ownerLabel() != null) line += "  |  Owner: " + item.ownerLabel();
                    if (item.dueText() != null) line += "  |  Due: " + item.dueText();
                    document.add(new Paragraph(line, body));
                }
                document.add(new Paragraph(" "));
            }
            addSection(document, "Follow-up email", meeting.followupEmail(), heading, body);
            document.close();
            return new ExportFile(filename(meeting.title(), "pdf"), "application/pdf", bytes.toByteArray());
        } catch (DocumentException error) {
            throw new IllegalStateException("Could not create the PDF export.", error);
        }
    }

    private void addSection(Document document, String title, String value, Font heading, Font body) throws DocumentException {
        if (value == null || value.isBlank()) return;
        document.add(new Paragraph(title, heading));
        document.add(new Paragraph(value, body));
        document.add(new Paragraph(" "));
    }

    private void addList(Document document, String title, java.util.List<String> values,
                         Font heading, Font body) throws DocumentException {
        if (values == null || values.isEmpty()) return;
        document.add(new Paragraph(title, heading));
        for (String item : values) document.add(new Paragraph("- " + item, body));
        document.add(new Paragraph(" "));
    }

    private String textContent(MeetingDetailsService.MeetingDetails meeting) {
        StringBuilder text = new StringBuilder();
        text.append(meeting.title()).append('\n');
        text.append("File: ").append(meeting.originalFilename()).append('\n');
        text.append("Status: ").append(meeting.status()).append('\n');
        if (meeting.createdAt() != null) text.append("Created: ").append(DateTimeFormatter.ISO_INSTANT.format(meeting.createdAt())).append('\n');
        appendSection(text, "Executive summary", meeting.executiveSummary());
        appendSection(text, "Detailed notes", meeting.detailedSummary());
        appendList(text, "Key discussion points", meeting.keyPoints());
        appendList(text, "Decisions", meeting.decisions());
        appendList(text, "Takeaways", meeting.takeaways());
        if (meeting.transcript() != null) appendSection(text, "Transcript", meeting.transcript().fullText());
        if (!meeting.actionItems().isEmpty()) {
            text.append("\nAction items\n");
            for (var item : meeting.actionItems()) {
                text.append(item.completed() ? "[x] " : "[ ] ").append(item.description());
                if (item.ownerLabel() != null) text.append(" | Owner: ").append(item.ownerLabel());
                if (item.dueText() != null) text.append(" | Due: ").append(item.dueText());
                text.append('\n');
            }
        }
        appendSection(text, "Follow-up email", meeting.followupEmail());
        return text.toString();
    }

    private void appendSection(StringBuilder text, String title, String value) {
        if (value != null && !value.isBlank()) text.append('\n').append(title).append("\n\n").append(value).append('\n');
    }

    private void appendList(StringBuilder text, String title, java.util.List<String> values) {
        if (values == null || values.isEmpty()) return;
        text.append('\n').append(title).append('\n');
        values.forEach(value -> text.append("- ").append(value).append('\n'));
    }

    private String filename(String title, String extension) {
        String name = title == null ? "meeting" : title.toLowerCase().replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-|-$", "");
        if (name.isBlank()) name = "meeting";
        return name + "." + extension;
    }

    public record ExportFile(String filename, String contentType, byte[] bytes) {}
}
