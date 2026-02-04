package com.example.fang;

import android.bluetooth.BluetoothSocket;
import android.util.Log;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

public class ConnectedThread extends Thread {
    private final BluetoothSocket socket;
    private final InputStream in;
    private final OutputStream out;
    private volatile boolean running = true;

    ConnectedThread(BluetoothSocket sock) throws IOException {
        socket = sock;
        in = socket.getInputStream();
        out = socket.getOutputStream();
    }

    void write(byte[] bytes) {
        try {
            out.write(bytes);
        }
        catch (IOException e) {
            Log.e("BT", "Write failed", e);
        }
    }

    void cancel() {
        running = false;
        try {
            socket.close();
        }
        catch (IOException ignored) {
        }
    }

}
