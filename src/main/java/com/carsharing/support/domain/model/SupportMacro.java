package com.carsharing.support.domain.model;

import com.carsharing.shared.domain.BaseAggregateRoot;
import com.carsharing.shared.domain.BusinessRuleViolationException;
import com.carsharing.shared.domain.Guard;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.envers.AuditTable;
import org.hibernate.envers.Audited;

/**
 * Aggregate root: a saved reply agents insert into a case and edit before sending. {@code {firstName}} in the body
 * is replaced with the requester's first name in the console. Retired, never deleted.
 * <p>
 * Also the persisted model (table {@code support.macros}).
 */
@Entity
@Table(name = "macros", schema = "support")
@Audited
@AuditTable(value = "macros_aud", schema = "support")
@SQLDelete(sql = "UPDATE support.macros SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class SupportMacro extends BaseAggregateRoot {

    public static final int MAX_TITLE = 80;
    public static final int MAX_BODY = CaseEntry.MAX_TEXT;

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private MacroId id;

    private String title;

    private String body;

    private boolean active;

    private SupportMacro(MacroId id, String title, String body) {
        this.id = Guard.notNull(id, "id");
        write(title, body);
        this.active = true;
    }

    public static SupportMacro create(MacroId id, String title, String body) {
        return new SupportMacro(id, title, body);
    }

    public void revise(String newTitle, String newBody) {
        if (!active) {
            throw new BusinessRuleViolationException("This macro is retired");
        }
        write(newTitle, newBody);
    }

    public void retire() {
        this.active = false;
    }

    private void write(String newTitle, String newBody) {
        String t = Guard.notBlank(newTitle, "title");
        String b = Guard.notBlank(newBody, "body");
        Guard.isTrue(t.length() <= MAX_TITLE, "A title is at most %d characters".formatted(MAX_TITLE));
        Guard.isTrue(b.length() <= MAX_BODY, "A macro is at most %d characters".formatted(MAX_BODY));
        this.title = t;
        this.body = b;
    }
}
