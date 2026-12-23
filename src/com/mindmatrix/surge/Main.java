package com.mindmatrix.surge;

import com.mindmatrix.surge.service.RideDispatchService;
import com.mindmatrix.surge.ui.ConsoleApp;

import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;

/** Entry point for the Surge Pricing & Slot Allocation Engine console application. */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) {
        ConsoleApp app = new ConsoleApp(
                new InputStreamReader(System.in, StandardCharsets.UTF_8),
                new PrintWriter(System.out, true),
                new RideDispatchService());
        app.run();
    }
}
