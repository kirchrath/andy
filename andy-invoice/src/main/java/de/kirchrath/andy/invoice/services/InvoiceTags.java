package de.kirchrath.andy.invoice.services;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.invoice.data.entity.Invoice;
import de.kirchrath.andy.invoice.data.entity.InvoiceTag;
import de.kirchrath.andy.invoice.data.repository.InvoiceTagRepository;

/**
 * The tags of invoices. They are stored in an own table; the invoice carries them as a transient list, which this class fills
 * and replaces. Tags are lowercase, trimmed, have single spaces, are at most {@value #MAX_LENGTH} characters long and
 * a invoice has at most {@value #MAX_TAGS} of them.
 */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class InvoiceTags {

    public static final int MAX_TAGS = 20;
    public static final int MAX_LENGTH = 30;

    private final InvoiceTagRepository invoiceTagRepository;
    private final JdbcAggregateTemplate aggregateTemplate;

    public InvoiceTags(InvoiceTagRepository invoiceTagRepository, JdbcAggregateTemplate aggregateTemplate) {
        this.invoiceTagRepository = invoiceTagRepository;
        this.aggregateTemplate = aggregateTemplate;
    }

    /** Trimmed, lowercase, single spaces, without a leading "#", cut to the maximum length, no duplicates. */
    @Transactional(propagation = Propagation.SUPPORTS)
    public List<String> normalize(List<String> tags) {
        if (tags == null) {
            return List.of();
        }
        return tags.stream()
                .filter(Objects::nonNull)
                .map(tag -> tag.strip().replaceFirst("^#+", "").strip().toLowerCase(Locale.ROOT).replaceAll("\\s+", " "))
                .map(tag -> tag.length() > MAX_LENGTH ? tag.substring(0, MAX_LENGTH).strip() : tag)
                .filter(tag -> !tag.isEmpty())
                .distinct()
                .limit(MAX_TAGS)
                .toList();
    }

    public Invoice load(Invoice invoice) {
        return invoice.toBuilder().tags(names(invoiceTagRepository.findByInvoiceId(invoice.id()))).build();
    }

    /** The invoices with their tags, loaded with one query. */
    public List<Invoice> load(List<Invoice> invoices) {
        var byId = invoiceTagRepository.findByInvoiceIdIn(invoices.stream().map(Invoice::id).toList()).stream()
                .collect(Collectors.groupingBy(InvoiceTag::invoiceId));
        return invoices.stream()
                .map(invoice -> invoice.toBuilder().tags(names(byId.getOrDefault(invoice.id(), List.of()))).build())
                .toList();
    }

    /** Replaces the tags of the saved invoice by the normalized given ones and returns the invoice with them. */
    public Invoice replace(Invoice invoice, List<String> tags) {
        var normalized = normalize(tags);
        invoiceTagRepository.deleteByInvoiceId(invoice.id());
        aggregateTemplate.insertAll(normalized.stream().map(tag -> new InvoiceTag(null, invoice.id(), tag)).toList());
        return invoice.toBuilder().tags(normalized.stream().sorted().toList()).build();
    }

    /** The ids of the invoices that have the tag. */
    public Set<UUID> idsOf(String tag) {
        return invoiceTagRepository.findByTag(normalizeOne(tag)).stream()
                .map(InvoiceTag::invoiceId)
                .collect(Collectors.toUnmodifiableSet());
    }

    /** All tags of the given invoices, sorted. */
    public List<String> tagsOf(Collection<UUID> invoiceIds) {
        return invoiceTagRepository.findByInvoiceIdIn(invoiceIds).stream()
                .map(InvoiceTag::tag)
                .distinct()
                .sorted(Comparator.naturalOrder())
                .toList();
    }

    private String normalizeOne(String tag) {
        var normalized = normalize(List.of(tag));
        return normalized.isEmpty() ? "" : normalized.getFirst();
    }

    private List<String> names(List<InvoiceTag> tags) {
        return tags.stream().map(InvoiceTag::tag).sorted().toList();
    }
}
