package de.kirchrath.andy.ask.services;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.StreamSupport;
import java.util.stream.Collectors;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.ask.converter.AskConversationMapper;
import de.kirchrath.andy.ask.converter.AskItemMapper;
import de.kirchrath.andy.ask.converter.AskMessageConverter;
import de.kirchrath.andy.ask.data.entity.AskConversation;
import de.kirchrath.andy.ask.data.entity.AskMessage;
import de.kirchrath.andy.ask.data.entity.AskRole;
import de.kirchrath.andy.ask.data.repository.AskConversationRepository;
import de.kirchrath.andy.ask.data.repository.AskItemRepository;
import de.kirchrath.andy.ask.data.repository.AskMessageRepository;
import de.kirchrath.andy.ask.dto.AskConversationDetailDto;
import de.kirchrath.andy.ask.dto.AskConversationDto;
import de.kirchrath.andy.ask.dto.AskItemDto;
import de.kirchrath.andy.ask.dto.AskMessageDto;
import de.kirchrath.andy.ask.exception.AskConversationNotFoundException;
import de.kirchrath.andy.platform.api.CurrentUser;

/** The conversations of the signed-in member in the tenant of the context. */
@Service
@Transactional
public class AskConversationDomainService {

    private static final int TITLE_LENGTH = 80;

    private final AskConversationRepository conversations;
    private final AskMessageRepository messages;
    private final AskItemRepository items;
    private final AskConversationMapper mapper;
    private final AskItemMapper itemMapper;
    private final AskMessageConverter messageConverter;
    private final CurrentUser currentUser;

    public AskConversationDomainService(AskConversationRepository conversations, AskMessageRepository messages, AskItemRepository items,
            AskConversationMapper mapper, AskItemMapper itemMapper, AskMessageConverter messageConverter, CurrentUser currentUser) {
        this.conversations = conversations;
        this.messages = messages;
        this.items = items;
        this.mapper = mapper;
        this.itemMapper = itemMapper;
        this.messageConverter = messageConverter;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public List<AskConversationDto> list() {
        return conversations.findByOwner(owner(), Sort.by(Sort.Order.desc("lastModifiedDate"), Sort.Order.asc("id"))).stream()
                .map(mapper::toDto)
                .toList();
    }

    public AskConversationDto create() {
        return mapper.toDto(conversations.save(AskConversation.builder().owner(owner()).title("").build()));
    }

    @Transactional(readOnly = true)
    public AskConversationDetailDto get(UUID id) {
        var conversation = find(id);
        return new AskConversationDetailDto(conversation.id(), conversation.title(), history(id));
    }

    public void delete(UUID id) {
        conversations.delete(find(id));
    }

    @Transactional(readOnly = true)
    public List<AskMessageDto> history(UUID conversationId) {
        find(conversationId);
        var all = messages.findByConversationIdOrderByCreatedDateAscIdAsc(conversationId);
        var existing = items(messageConverter.sourceIds(all));
        return all.stream().map(message -> messageConverter.toDto(message, existing)).toList();
    }

    /** The first question names the conversation. */
    public AskMessageDto addQuestion(UUID conversationId, String text) {
        var conversation = find(conversationId);
        var title = conversation.title().isEmpty() ? conversation.toBuilder().title(abbreviate(text)).build() : conversation;
        conversations.save(title);
        return save(conversationId, AskRole.MEMBER, text, List.of());
    }

    public AskMessageDto addAnswer(UUID conversationId, String text, List<UUID> sources) {
        conversations.save(find(conversationId));
        return save(conversationId, AskRole.ASSISTANT, text, sources);
    }

    private AskMessageDto save(UUID conversationId, AskRole role, String text, List<UUID> sources) {
        var saved = messages.save(AskMessage.builder()
                .conversationId(conversationId)
                .role(role)
                .content(text)
                .sources(sources.stream().map(UUID::toString).toList())
                .build());
        var existing = items(sources);
        return messageConverter.toDto(saved, existing);
    }

    private Map<UUID, AskItemDto> items(List<UUID> ids) {
        return StreamSupport.stream(items.findAllById(ids).spliterator(), false)
                .map(itemMapper::toDto)
                .collect(Collectors.toMap(AskItemDto::id, Function.identity()));
    }

    private AskConversation find(UUID id) {
        return conversations.findByIdAndOwner(id, owner()).orElseThrow(() -> new AskConversationNotFoundException(id));
    }

    private String owner() {
        return currentUser.id().orElseThrow(() -> new IllegalStateException("A conversation needs a signed-in user"));
    }

    private static String abbreviate(String text) {
        var line = text.strip().replaceAll("\\s+", " ");
        return line.length() <= TITLE_LENGTH ? line : line.substring(0, TITLE_LENGTH - 1) + "…";
    }
}
