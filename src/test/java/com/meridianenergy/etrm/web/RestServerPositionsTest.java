package com.meridianenergy.etrm.web;

import com.meridianenergy.etrm.TestDb;
import com.meridianenergy.etrm.core.DbConnectionManager;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.ServerSocket;
import java.net.URL;
import java.sql.Connection;
import java.sql.Statement;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class RestServerPositionsTest {

    private static RestServer server;
    private static int port;

    @BeforeClass
    public static void beforeClass() throws Exception {
        TestDb.initialize();
        try (ServerSocket socket = new ServerSocket(0)) {
            port = socket.getLocalPort();
        }
        server = new RestServer();
        server.start(port);
    }

    @AfterClass
    public static void afterClass() {
        server.stop();
    }

    @Test
    public void positionsCarryInstrumentCodes() throws Exception {
        String body = get("/positions");
        assertTrue(body.startsWith("{\"positions\":[{\"book\":"));
        assertTrue(body.contains("\"instrumentCode\":\"BRENT_PHYS\""));
        assertFalse(body.contains("\"instrumentCode\":\"\""));
    }

    @Test
    public void bookPositionsUseScopedFormat() throws Exception {
        String body = get("/positions/CRUDE-LDN");
        assertTrue(body.startsWith("[{\"book\":\"CRUDE-LDN\","
                + "\"instrument_code\":"));
        assertFalse(body.contains("PRODUCTS-HOU"));
    }

    @Test
    public void unknownBookReturnsEmptyArray() throws Exception {
        assertEquals("[]", get("/positions/NO-SUCH-BOOK"));
    }

    @Test
    public void instrumentCodeChangeShowsOnNextRequest() throws Exception {
        assertTrue(get("/positions").contains("\"BRENT_PHYS\""));
        execute("UPDATE instrument SET code='BRENT_RENAMED' "
                + "WHERE code='BRENT_PHYS'");
        try {
            String body = get("/positions");
            assertTrue(body.contains("\"BRENT_RENAMED\""));
            assertFalse(body.contains("\"BRENT_PHYS\""));
        } finally {
            execute("UPDATE instrument SET code='BRENT_PHYS' "
                    + "WHERE code='BRENT_RENAMED'");
        }
    }

    private static void execute(String sql) throws Exception {
        try (Connection connection = DbConnectionManager.getConnection();
                Statement statement = connection.createStatement()) {
            statement.executeUpdate(sql);
        }
    }

    private static String get(String path) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(
                "http://localhost:" + port + path).openConnection();
        assertEquals(200, connection.getResponseCode());
        try (InputStream input = connection.getInputStream()) {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int read;
            while ((read = input.read(buffer)) != -1) {
                output.write(buffer, 0, read);
            }
            return new String(output.toByteArray(), "UTF-8");
        }
    }
}
