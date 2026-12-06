/*
 * Copyright (C) 2026 ThinkingRock contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package au.com.trgtd.tr.calendar.ical4j.impl;

import com.eclipsesource.json.Json;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import static org.junit.Assert.*;

public class GoogleAuthorizationTest {
    @Test
    public void usesS256Pkce() {
        assertEquals("E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM",
                GoogleAuthorization.challenge("dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"));
    }

    @Test
    public void requiresBothCalendarPermissionsIncludingForExistingConnections() throws Exception {
        GoogleAuthorization.requireCalendarScopes(Json.parse("""
                {"scope":"https://www.googleapis.com/auth/calendar.events.readonly https://www.googleapis.com/auth/calendar.calendarlist.readonly"}
                """).asObject());
        try {
            GoogleAuthorization.requireCalendarScopes(Json.parse("""
                    {"scope":"https://www.googleapis.com/auth/calendar.events.owned.readonly"}
                    """).asObject());
            fail("Expected reconnection for an old or partially granted connection");
        } catch (IOException expected) {
            assertTrue(expected.getMessage().contains("Connect"));
        }
    }

    @Test
    public void rejectsWrongStateBeforeAcceptingAuthorizationCode() throws Exception {
        try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))) {
            CompletableFuture<String> result = CompletableFuture.supplyAsync(() -> {
                try {
                    return GoogleAuthorization.receiveCode(server, "expected");
                } catch (Exception ex) {
                    throw new java.util.concurrent.CompletionException(ex);
                }
            });
            assertTrue(callback(server.getLocalPort(), "code=wrong&state=wrong").contains("400"));
            assertTrue(callback(server.getLocalPort(), "code=right&state=expected").contains("200"));
            assertEquals("right", result.get(5, TimeUnit.SECONDS));
        }
    }

    private static String callback(int port, String query) throws Exception {
        try (Socket socket = new Socket("127.0.0.1", port)) {
            socket.setSoTimeout(5000);
            socket.getOutputStream().write(("GET /?" + query + " HTTP/1.1\r\nHost: localhost\r\n\r\n")
                    .getBytes(StandardCharsets.US_ASCII));
            return new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.US_ASCII)).readLine();
        }
    }
}
