package dev.freddy.presta;

import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties="spring.datasource.url=jdbc:h2:mem:lab")
class EquipmentApiTest {
    @LocalServerPort int port;
    @Autowired JdbcClient db;
    EquipmentClient client;
    final Map<String,Object> loan = Map.of("borrower","GR-2","due","2099-01-15","version",0);

    @BeforeEach void setup() { client = new EquipmentClient(port); }

    void create(String code) throws Exception {
        assertEquals(201,client.request("POST","",Map.of("code",code,"label","Laptop")).statusCode());
    }

    @Test void crudAndStaleVersion() throws Exception {
        create("A");
        var rename = Map.of("label","Microscopio","version",0);
        assertEquals(200,client.request("PUT","/A",rename).statusCode());
        assertEquals(409,client.request("PUT","/A",rename).statusCode());
        assertTrue(client.request("GET","/A",null).body().contains("Microscopio"));
        assertEquals(204,client.request("DELETE","/A?version=1",null).statusCode());
        assertEquals(404,client.request("GET","/A",null).statusCode());
    }

    @Test void oneWinnerWhenTwoGroupsBorrow() throws Exception {
        create("B");
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            var gate = new CyclicBarrier(2);
            Callable<Integer> attempt = () -> {
                gate.await(5,TimeUnit.SECONDS);
                return client.request("POST","/B/loans",loan).statusCode();
            };
            var a = pool.submit(attempt);
            var b = pool.submit(attempt);
            assertEquals(Set.of(200,409),Set.of(a.get(),b.get()));
        }
        assertEquals(409,client.request("DELETE","/B?version=1",null).statusCode());
        assertEquals(200,client.request("DELETE","/B/loans?version=1",null).statusCode());
        assertEquals(2,db.sql("SELECT count(*) FROM loan_event WHERE code='B'").query(Integer.class).single());
    }

    @Test void desktopClientDecodesLoanDate() throws Exception {
        create("C");
        var list = client.execute("POST","/C/loans",loan);
        var item = Arrays.stream(list).filter(e -> e.code().equals("C")).findFirst().orElseThrow();
        assertEquals("2099-01-15", item.due().toString());
        assertTrue(item.onLoan());
    }

    @Test void failedKitRollsBackAssignmentsAndAudit() throws Exception {
        create("K1");
        create("K2");
        client.execute("POST","/K2/loans",loan);
        var kit = Map.of("borrower","GR-1","due","2099-05-04","versions",Map.of("K1",0,"K2",0));
        assertEquals(409,client.request("POST","/kit-loans",kit).statusCode());
        assertEquals(0,db.sql("SELECT count(*) FROM loan_event WHERE code='K1'").query(Integer.class).single());
        assertEquals(0,db.sql("SELECT version FROM equipment WHERE code='K1'").query(Long.class).single());
    }

    @Test void lendsCompleteKit() throws Exception {
        create("L1");
        create("L2");
        var kit = Map.of("borrower","GR-1","due","2099-05-04","versions",Map.of("L1",0,"L2",0));
        var result = client.execute("POST","/kit-loans",kit);
        assertEquals(2,Arrays.stream(result).filter(e -> "GR-1".equals(e.borrower())).count());
    }

    @Test void validatesPayload() throws Exception {
        assertEquals(400,client.request("POST","",Map.of("code","a/b","label","")).statusCode());
        create("D");
        assertEquals(409,client.request("POST","",Map.of("code","D","label","Otro")).statusCode());
        var past = Map.of("borrower","G2","due","2001-01-01","version",0);
        assertEquals(400,client.request("POST","/D/loans",past).statusCode());
    }
}
