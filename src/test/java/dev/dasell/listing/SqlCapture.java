package dev.dasell.listing;

import org.hibernate.resource.jdbc.spi.StatementInspector;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Hibernate가 실제로 보낸 SQL을 모은다. 실행 계획을 그 SQL 그대로 보기 위해서. */
public class SqlCapture implements StatementInspector {
    public static final List<String> SQL = new CopyOnWriteArrayList<>();

    @Override
    public String inspect(String sql) {
        SQL.add(sql);
        return sql;
    }
}
