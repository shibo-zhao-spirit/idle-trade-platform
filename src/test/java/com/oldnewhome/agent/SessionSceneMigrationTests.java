package com.oldnewhome.agent;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.oldnewhome.agent.session.JdbcSessionStore;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import java.time.Instant;
import static org.junit.jupiter.api.Assertions.*;

class SessionSceneMigrationTests {
 @Test void existingSessionsMigrateToSupportScene(){
  DriverManagerDataSource ds=new DriverManagerDataSource("jdbc:h2:mem:migration;MODE=PostgreSQL;DB_CLOSE_DELAY=-1","sa","");JdbcTemplate db=new JdbcTemplate(ds);
  db.execute("CREATE TABLE agent_sessions (id VARCHAR(64) PRIMARY KEY,user_id VARCHAR(128) NOT NULL,title VARCHAR(255),created_at TIMESTAMP NOT NULL,updated_at TIMESTAMP NOT NULL)");Instant now=Instant.parse("2026-01-01T00:00:00Z");db.update("INSERT INTO agent_sessions(id,user_id,title,created_at,updated_at) VALUES(?,?,?,?,?)","old","u","legacy",java.sql.Timestamp.from(now),java.sql.Timestamp.from(now));
  JdbcSessionStore store=new JdbcSessionStore(db,new ObjectMapper());store.initialize();assertEquals("support",store.detail("old","u").scene());store.initialize();assertEquals("support",store.list("u","support").get(0).scene());
 }
}
