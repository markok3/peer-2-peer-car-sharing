package com.carsharing.support.domain.model;

import com.carsharing.shared.domain.BaseAggregateRoot;
import com.carsharing.shared.domain.Guard;
import com.carsharing.support.domain.enums.EntryAuthor;
import com.carsharing.support.domain.enums.EntryVisibility;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.type.SqlTypes;
import org.hibernate.envers.AuditTable;
import org.hibernate.envers.Audited;

/**
 * Aggregate root: one entry of a case's thread. The requester's message, an agent's public reply, an agent's
 * internal note (staff only) or a system line. Created only by {@link SupportCase}, which numbers it 1, 2, 3...;
 * an entry never changes.
 * <p>
 * Also the persisted model (table {@code support.case_entries}).
 */
@Entity
@Table(name = "case_entries", schema = "support")
@Audited
@AuditTable(value = "case_entries_aud", schema = "support")
@SQLDelete(sql = "UPDATE support.case_entries SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class CaseEntry extends BaseAggregateRoot {

    public static final int MAX_TEXT = 5000;

    /** Photos one message may carry (support photos). */
    public static final int MAX_PHOTOS = 10;

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private CaseEntryId id;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "case_id"))
    private SupportCaseId caseId;

    /** 1, 2, 3... inside the case. */
    private long sequence;

    @Enumerated(EnumType.STRING)
    private EntryAuthor authorRole;

    /** The requester's or agent's account id; {@code null} for system lines. */
    private UUID authorId;

    /** The author's name as staff see it; {@code null} for system lines. */
    private String authorName;

    @Enumerated(EnumType.STRING)
    private EntryVisibility visibility;

    /** {@code null} for a message of photos only. */
    private String text;

    /** Media images attached to the entry, in order (JSONB); empty for most entries. */
    @JdbcTypeCode(SqlTypes.JSON)
    private List<UUID> photoIds = new ArrayList<>();

    private Instant writtenAt;

    /** The other module's event this system line came from, so a redelivered event adds nothing (claims v2). */
    private UUID sourceEventId;

    private CaseEntry(CaseEntryId id, SupportCaseId caseId, long sequence, EntryAuthor authorRole, UUID authorId,
                      String authorName, EntryVisibility visibility, EntryBody body, Instant writtenAt) {
        this.id = Guard.notNull(id, "id");
        this.caseId = Guard.notNull(caseId, "caseId");
        Guard.isTrue(sequence > 0, "An entry's sequence starts at 1");
        this.sequence = sequence;
        this.authorRole = Guard.notNull(authorRole, "authorRole");
        this.authorId = authorId;
        this.authorName = authorName;
        this.visibility = Guard.notNull(visibility, "visibility");
        Guard.notNull(body, "body");
        this.text = body.text();
        this.photoIds = new ArrayList<>(body.photoIds());
        this.writtenAt = Guard.notNull(writtenAt, "writtenAt");
    }

    static CaseEntry byRequester(CaseEntryId id, SupportCaseId caseId, long sequence, Requester requester,
                                 EntryBody body, Instant now) {
        return new CaseEntry(id, caseId, sequence, EntryAuthor.REQUESTER, requester.accountId(),
                requester.displayName(), EntryVisibility.PUBLIC, body, now);
    }

    static CaseEntry byAgent(CaseEntryId id, SupportCaseId caseId, long sequence, Assignee agent,
                             EntryVisibility visibility, EntryBody body, Instant now) {
        return new CaseEntry(id, caseId, sequence, EntryAuthor.AGENT, agent.agentId(), agent.name(), visibility,
                body, now);
    }

    static CaseEntry bySystemFor(UUID sourceEventId, CaseEntryId id, SupportCaseId caseId, long sequence,
                                 String text, Instant now) {
        CaseEntry entry = bySystem(id, caseId, sequence, EntryVisibility.INTERNAL, text, now);
        entry.sourceEventId = Guard.notNull(sourceEventId, "sourceEventId");
        return entry;
    }

    static CaseEntry bySystem(CaseEntryId id, SupportCaseId caseId, long sequence, EntryVisibility visibility,
                              String text, Instant now) {
        return new CaseEntry(id, caseId, sequence, EntryAuthor.SYSTEM, null, null, visibility, EntryBody.text(text),
                now);
    }

    /** The attached photos' image ids, in order. */
    public List<UUID> getPhotoIds() {
        return List.copyOf(Objects.requireNonNullElse(photoIds, List.of()));
    }

    public boolean isPublic() {
        return visibility == EntryVisibility.PUBLIC;
    }

    /** The name the requester sees: an agent's first name, otherwise the author's name. */
    public String authorNameForRequester() {
        if (authorRole == EntryAuthor.AGENT && Objects.nonNull(authorName)) {
            return authorName.split("\\s+")[0];
        }
        return authorName;
    }
}
