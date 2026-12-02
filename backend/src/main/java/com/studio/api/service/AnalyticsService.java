package com.studio.api.service;

import com.studio.api.domain.RecordingOrder;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import java.util.List;

@Service
public class AnalyticsService {
    public record Summary(long total, long active, long archived, long withDeposit, double averageHours,
                          List<Bucket> byClient, List<Bucket> byStatus, List<Bucket> byPriceBand) {}
    public record Bucket(String label, long total) {}

    private final JdbcTemplate db;
    public AnalyticsService(JdbcTemplate db) { this.db = db; }

    @Transactional(readOnly=true, isolation=Isolation.REPEATABLE_READ)
    public Summary summary() {
        var clients = buckets("""
                SELECT c.full_name,count(*) FROM recording_orders o JOIN clients c ON o.client_id=c.id
                GROUP BY c.id,c.full_name ORDER BY count(*) DESC,c.full_name,c.id
                """);
        var statuses = buckets("SELECT status,count(*) FROM recording_orders GROUP BY status ORDER BY status");
        var bands = buckets("SELECT " + RecordingOrder.PRICE_BAND + " AS band,count(*) FROM recording_orders GROUP BY band ORDER BY band");
        return db.queryForObject("""
                SELECT count(*),count(*) FILTER(WHERE NOT archived),count(*) FILTER(WHERE archived),
                count(*) FILTER(WHERE deposit_paid),coalesce(avg(hours),0) FROM recording_orders
                """, (rs,row) -> new Summary(rs.getLong(1), rs.getLong(2), rs.getLong(3),
                rs.getLong(4), rs.getDouble(5), clients, statuses, bands));
    }

    private List<Bucket> buckets(String sql) {
        return db.query(sql, (rs,row) -> new Bucket(rs.getString(1), rs.getLong(2)));
    }
}
