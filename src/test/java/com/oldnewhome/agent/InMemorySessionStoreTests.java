package com.oldnewhome.agent;
import com.fasterxml.jackson.databind.ObjectMapper;import com.oldnewhome.agent.session.InMemorySessionStore;import org.junit.jupiter.api.Test;import java.time.Instant;import java.util.List;import static org.junit.jupiter.api.Assertions.*;
class InMemorySessionStoreTests {
 @Test void supportsOwnershipAppendListAndDelete(){InMemorySessionStore mem=new InMemorySessionStore(new ObjectMapper());String id="mem";mem.create(id,"u",Instant.now());assertTrue(mem.exists(id,"u"));mem.append(id,"u","hi","hello",List.of(),null,null,null,null,Instant.now(),"hi");assertEquals(2,mem.detail(id,"u").messageCount());assertEquals("hi",mem.list("u").get(0).title());assertFalse(mem.exists(id,"other"));assertFalse(mem.delete(id,"other"));assertTrue(mem.delete(id,"u"));assertNull(mem.detail(id,"u"));}
}
