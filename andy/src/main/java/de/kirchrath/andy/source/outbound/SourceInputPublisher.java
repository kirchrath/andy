package de.kirchrath.andy.source.outbound;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.platform.api.EventPublisher;
import de.kirchrath.andy.platform.api.InputAttachments;
import de.kirchrath.andy.source.api.SourceInputEventDto;
import de.kirchrath.andy.source.config.SourceTopicProperties;

/** Hands the emails a source read to the analysis. */
@Component
public class SourceInputPublisher {

    private final EventPublisher eventPublisher;
    private final SourceTopicProperties topics;
    private final InputAttachments inputAttachments;

    public SourceInputPublisher(EventPublisher eventPublisher, SourceTopicProperties topics, InputAttachments inputAttachments) {
        this.eventPublisher = eventPublisher;
        this.topics = topics;
        this.inputAttachments = inputAttachments;
    }

    /** A Markdown file in the version with this hash; the same file with the same content results into one input. */
    public void publish(UUID sourceId, String triggeredBy, String path, String hash, String text) {
        var externalId = path + "@" + hash;
        var id = UUID.nameUUIDFromBytes((sourceId + ":" + externalId).getBytes(StandardCharsets.UTF_8));
        eventPublisher.publish(topics.sourceInput(), id, new SourceInputEventDto(id, sourceId, externalId, null, path, text, triggeredBy));
    }

    /** The id of the input follows from source and email, so an email published twice results into one input. */
    public void publish(UUID sourceId, String triggeredBy, long uidValidity, FetchedMail mail) {
        var externalId = uidValidity + ":" + mail.uid();
        var id = UUID.nameUUIDFromBytes((sourceId + ":" + externalId).getBytes(StandardCharsets.UTF_8));
        mail.attachments().forEach(attachment -> inputAttachments.add(id, attachment.fileName(), attachment.content()));
        eventPublisher.publish(topics.sourceInput(), id,
                new SourceInputEventDto(id, sourceId, externalId, mail.from(), mail.subject(), mail.text(), triggeredBy));
    }
}
