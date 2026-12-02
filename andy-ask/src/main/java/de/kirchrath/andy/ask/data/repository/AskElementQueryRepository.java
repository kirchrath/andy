package de.kirchrath.andy.ask.data.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import de.kirchrath.andy.ask.data.entity.AskElement;
import de.kirchrath.andy.ask.data.entity.ElementKind;
import de.kirchrath.andy.ask.data.entity.LifeArea;
import de.kirchrath.andy.ask.data.query.ElementCriteria;
import de.kirchrath.andy.ask.data.query.ElementHit;

/**
 * The questions' searches over {@code ask_element}. Every query is limited to one life area; the values always are bound
 * parameters, only fixed fragments are put into the SQL.
 */
@Repository
public class AskElementQueryRepository {

    /** The date an element is looked for by: due date, beginning, creation (none for projects). */
    private static final String DATE = """
            CASE e.kind WHEN 'TASK' THEN e.due_date WHEN 'APPOINTMENT' THEN e.start_date
                        WHEN 'PROJECT' THEN NULL ELSE e.created_date END""";

    private final JdbcClient jdbcClient;

    public AskElementQueryRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public List<ElementHit> search(ElementCriteria criteria) {
        var parameters = new java.util.HashMap<String, Object>();
        var where = where(criteria, parameters);
        var sql = "SELECT e.*, p.title AS project_name FROM ask_element e "
                + "LEFT JOIN ask_element p ON p.id = e.project_id AND p.kind = 'PROJECT' WHERE " + where
                + " ORDER BY " + order(criteria) + " LIMIT :limit";
        parameters.put("limit", criteria.limit());
        return jdbcClient.sql(sql).params(parameters).query(AskElementQueryRepository::hit).list();
    }

    public long count(ElementCriteria criteria) {
        var parameters = new java.util.HashMap<String, Object>();
        var where = where(criteria, parameters);
        return jdbcClient.sql("SELECT count(*) FROM ask_element e WHERE " + where).params(parameters)
                .query(Long.class).single();
    }

    public Map<ElementKind, Long> countByKind(ElementCriteria criteria) {
        var parameters = new java.util.HashMap<String, Object>();
        var where = where(criteria, parameters);
        return jdbcClient.sql("SELECT e.kind, count(*) AS total FROM ask_element e WHERE " + where + " GROUP BY e.kind")
                .params(parameters)
                .query((rs, rowNum) -> Map.entry(ElementKind.valueOf(rs.getString("kind")), rs.getLong("total")))
                .list().stream().collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    public Optional<ElementHit> find(LifeArea area, UUID id) {
        return jdbcClient.sql("SELECT e.*, p.title AS project_name FROM ask_element e "
                        + "LEFT JOIN ask_element p ON p.id = e.project_id AND p.kind = 'PROJECT' "
                        + "WHERE e.area = :area AND e.id = :id")
                .param("area", area.name()).param("id", id)
                .query(AskElementQueryRepository::hit).optional();
    }

    /** The tags in use in the area, most used first. */
    public List<String> tags(LifeArea area, int limit) {
        return jdbcClient.sql("SELECT tag FROM (SELECT unnest(tags) AS tag FROM ask_element WHERE area = :area) t "
                        + "GROUP BY tag ORDER BY count(*) DESC, tag LIMIT :limit")
                .param("area", area.name()).param("limit", limit)
                .query(String.class).list();
    }

    private static String where(ElementCriteria criteria, Map<String, Object> parameters) {
        var conditions = new ArrayList<String>();
        conditions.add("e.area = :area");
        parameters.put("area", criteria.area().name());
        if (!criteria.kinds().isEmpty()) {
            conditions.add("e.kind IN (:kinds)");
            parameters.put("kinds", criteria.kinds().stream().map(Enum::name).toList());
        }
        if (criteria.currentOnly()) {
            conditions.add("e.active AND (e.kind <> 'APPOINTMENT' OR e.end_date > :now)");
            parameters.put("now", criteria.now());
        }
        if (criteria.projectId() != null) {
            conditions.add("(e.project_id = :project OR e.id = :project)");
            parameters.put("project", criteria.projectId());
        }
        if (criteria.tag() != null) {
            conditions.add("lower(:tag) = ANY (SELECT lower(t) FROM unnest(e.tags) t)");
            parameters.put("tag", criteria.tag());
        }
        for (var i = 0; i < criteria.words().size(); i++) {
            conditions.add("(e.title ILIKE :word%1$d OR e.body ILIKE :word%1$d OR EXISTS (SELECT 1 FROM unnest(e.tags) t "
                    .formatted(i) + "WHERE t ILIKE :word" + i + "))");
            parameters.put("word" + i, "%" + escape(criteria.words().get(i)) + "%");
        }
        if (criteria.from() != null || criteria.until() != null) {
            var from = criteria.from() == null ? "" : " AND %s >= :from";
            var until = criteria.until() == null ? "" : " AND %s < :until";
            var overlap = (criteria.from() == null ? "" : " AND e.end_date > :from")
                    + (criteria.until() == null ? "" : " AND e.start_date < :until");
            conditions.add("CASE WHEN e.kind = 'APPOINTMENT' THEN (TRUE" + overlap + ") ELSE (" + DATE
                    + " IS NOT NULL" + from.formatted(DATE) + until.formatted(DATE) + ") END");
            parameters.put("from", criteria.from());
            parameters.put("until", criteria.until());
        }
        return String.join(" AND ", conditions);
    }

    private static String order(ElementCriteria criteria) {
        return switch (criteria.sort()) {
            case CHANGED_DESC -> "e.changed_date DESC, e.id";
            case DATE_ASC -> "(" + DATE + ") ASC NULLS LAST, e.changed_date DESC, e.id";
            case DATE_DESC -> "(" + DATE + ") DESC NULLS LAST, e.changed_date DESC, e.id";
        };
    }

    private static String escape(String word) {
        return word.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private static ElementHit hit(ResultSet rs, int rowNum) throws SQLException {
        return new ElementHit(
                new AskElement(
                        rs.getObject("id", UUID.class),
                        ElementKind.valueOf(rs.getString("kind")),
                        LifeArea.valueOf(rs.getString("area")),
                        rs.getString("title"),
                        rs.getString("body"),
                        rs.getString("status"),
                        rs.getBoolean("active"),
                        rs.getObject("due_date", OffsetDateTime.class),
                        rs.getObject("start_date", OffsetDateTime.class),
                        rs.getObject("end_date", OffsetDateTime.class),
                        rs.getBoolean("all_day"),
                        rs.getString("location"),
                        rs.getObject("project_id", UUID.class),
                        List.of((String[]) rs.getArray("tags").getArray()),
                        rs.getLong("element_version"),
                        rs.getObject("created_date", OffsetDateTime.class),
                        rs.getObject("changed_date", OffsetDateTime.class)),
                rs.getString("project_name"));
    }
}
