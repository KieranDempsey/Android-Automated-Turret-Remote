package com.example.fang;

import android.Manifest;
import android.annotation.SuppressLint;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ImageButton;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.RequiresApi;
import androidx.annotation.RequiresPermission;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.io.IOException;
import java.util.UUID;





public class MainActivity extends AppCompatActivity implements View.OnTouchListener {
    private static final UUID SSP_UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");
    private final String macAddress = "B1:85:F1:0A:DC:30";
    private BluetoothAdapter adapter;
    private BluetoothSocket socket;
    private ConnectedThread connectedThread;
    private final Handler repeatHandler = new Handler();
    private boolean moveHolding = false;
    private byte moveCommand = 0x00;
    private boolean fireHolding = false;
    private byte fireCommand = 0x00;
    private static final int REPEAT_DELAY_MS = 500;

    private final ActivityResultLauncher<String[]> btPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                if (Boolean.TRUE.equals(result.get(Manifest.permission.BLUETOOTH_CONNECT)) &&
                        Boolean.TRUE.equals(result.get(Manifest.permission.BLUETOOTH_SCAN))) {
                    connectDevice(macAddress);

                } else {
                    Toast.makeText(this, "Bluetooth permissions are required",
                            Toast.LENGTH_LONG).show();
                }
            });


    @RequiresApi(api = Build.VERSION_CODES.S)
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        adapter = BluetoothAdapter.getDefaultAdapter();
        if (adapter == null) {
            Toast.makeText(this, "Bluetooth is not available", Toast.LENGTH_LONG).show();
            return;
        }

        ImageButton upArrow = findViewById(R.id.upArrow);
        upArrow.setOnTouchListener(this);
        ImageButton downArrow = findViewById(R.id.downArrow);
        downArrow.setOnTouchListener(this);
        ImageButton leftArrow = findViewById(R.id.leftArrow);
        leftArrow.setOnTouchListener(this);
        ImageButton rightArrow = findViewById(R.id.rightArrow);
        rightArrow.setOnTouchListener(this);
        ImageButton fireButton = findViewById(R.id.fireButton);
        fireButton.setOnTouchListener(this);

        btPermissionLauncher.launch(new String[]{
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN
        });

    }

    private void connectDevice(String mac) {
        new Thread(() -> {
            try {
                if (!adapter.isEnabled()) {
                    runOnUiThread(() -> Toast.makeText(this, "Bluetooth is not enabled",
                            Toast.LENGTH_SHORT).show());
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    if (checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                        runOnUiThread(() -> Toast.makeText(this, "Missing BLUETOOTH_CONNECT permission", Toast.LENGTH_SHORT).show());
                    }
                }

                BluetoothDevice device = adapter.getRemoteDevice(mac);
                if (adapter.isDiscovering()) adapter.cancelDiscovery();
                socket = device.createRfcommSocketToServiceRecord(SSP_UUID);
                socket.connect();
                connectedThread = new ConnectedThread(socket);
                connectedThread.start();
                runOnUiThread(() -> Toast.makeText(this, "Connected to device", Toast.LENGTH_SHORT).show());
                Log.d("BT", "Connected to device");
            }
            catch (IOException e) {
                Log.e("BT", "Error connecting to device", e);
                runOnUiThread(() -> Toast.makeText(this, "Error connecting to device", Toast.LENGTH_SHORT).show());
                closeSocketQuietly();
            }
        }).start();
    }

    private void closeSocketQuietly() {
        try {
            if (connectedThread != null) {
                connectedThread.cancel();
                connectedThread = null;
            }
            if (socket != null) {
                socket.close();
                socket = null;
            }
        }
        catch (IOException ignored) {}
    }

    private void sendByte(final byte[] data) {
        if (connectedThread != null) {
            connectedThread.write(data);
        }
        else {
            Toast.makeText(this, "Not connected", Toast.LENGTH_SHORT).show();
        }
    }

    private final Runnable moveRunnable = new Runnable() {
        @Override
        public void run() {
            if (moveHolding) {
                sendByte(new byte[]{moveCommand});
                repeatHandler.postDelayed(this, REPEAT_DELAY_MS);
                Log.d("Move", String.valueOf(moveCommand));
            }
        }
    };

    private final Runnable fireRunnable = new Runnable() {
        @Override
        public void run() {
            if (fireHolding) {
                sendByte(new byte[]{fireCommand});
                repeatHandler.postDelayed(this, REPEAT_DELAY_MS);
                Log.d("Fire", "Fire button pressed");
            }
        }
    };

    public boolean onTouch(View v, MotionEvent event) {
        boolean isMoveButton = false;
        boolean isFireButton = false;

        switch (v.getId()) {
            case R.id.upArrow:
                isMoveButton = true;
                moveCommand = 0x01;
                break;
            case R.id.downArrow:
                isMoveButton = true;
                moveCommand = 0x02;
                break;
            case R.id.leftArrow:
                isMoveButton = true;
                moveCommand = 0x03;
                break;
            case R.id.rightArrow:
                isMoveButton = true;
                moveCommand = 0x04;
                break;
            case R.id.fireButton:
                isFireButton = true;
                fireCommand = 0x05;
                break;
            default:
                return false;
        }

        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            if (isMoveButton) {
                if (!moveHolding) {
                    moveHolding = true;
                    sendByte(new byte[]{moveCommand});
                    repeatHandler.postDelayed(moveRunnable, REPEAT_DELAY_MS);
                }
                return true;
            }
            if (isFireButton) {
                if (!fireHolding) {
                    fireHolding = true;
                    sendByte(new byte[]{fireCommand});
                    repeatHandler.postDelayed(fireRunnable, REPEAT_DELAY_MS);
                }
                return true;
            }
        }
        else if (action == MotionEvent.ACTION_UP) {
            if (isMoveButton) {
                moveHolding = false;
                repeatHandler.removeCallbacks(moveRunnable); // stop repeating
                return true;
            }
            if (isFireButton) {
                fireHolding = false;
                repeatHandler.removeCallbacks(fireRunnable); // stop repeating
                return true;
            }
        }
        return false;
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        moveHolding = false;
        fireHolding = false;
        repeatHandler.removeCallbacksAndMessages(null);
        closeSocketQuietly();
    }
}