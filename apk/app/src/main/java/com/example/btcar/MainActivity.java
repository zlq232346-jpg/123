package com.example.btcar;

import android.Manifest;
import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.SeekBar;
import android.widget.TextView;

import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Set;
import java.util.UUID;

/**
 * 蓝牙小车遥控（HC-05 / HC-06，经典蓝牙 SPP）
 *
 * 与单片机固件约定（单字节指令）：
 *   0x01 前进   0x02 左转   0x03 停止   0x04 右转
 *   0x05 后退   0x06 原地左转   0x07 原地右转
 *   0x08~0x0F 调速（1/4/8/12/16/20/24/28，占空比 3%~87%）
 */
public class MainActivity extends Activity {

    private static final UUID SPP_UUID =
            UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");

    private BluetoothAdapter adapter;
    private BluetoothSocket socket;
    private OutputStream out;

    private TextView status;
    private TextView speedText;
    private ArrayAdapter<String> listAdapter;
    private final ArrayList<BluetoothDevice> devices = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        status = findViewById(R.id.status);
        speedText = findViewById(R.id.speedText);
        ListView deviceList = findViewById(R.id.deviceList);

        listAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_list_item_1, new ArrayList<String>());
        deviceList.setAdapter(listAdapter);

        adapter = BluetoothAdapter.getDefaultAdapter();
        if (adapter == null) {
            status.setText("本机没有蓝牙模块");
            return;
        }

        // Android 12 起需要运行时申请蓝牙权限
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            requestPermissions(new String[]{
                    Manifest.permission.BLUETOOTH_CONNECT,
                    Manifest.permission.BLUETOOTH_SCAN}, 1);
        }

        findViewById(R.id.btnRefresh).setOnClickListener(v -> loadBonded());

        deviceList.setOnItemClickListener((parent, view, pos, id) -> {
            if (pos >= 0 && pos < devices.size()) connect(devices.get(pos));
        });

        findViewById(R.id.btnForward).setOnClickListener(v -> send(0x01));
        findViewById(R.id.btnLeft).setOnClickListener(v -> send(0x02));
        findViewById(R.id.btnStop).setOnClickListener(v -> send(0x03));
        findViewById(R.id.btnRight).setOnClickListener(v -> send(0x04));
        findViewById(R.id.btnBack).setOnClickListener(v -> send(0x05));
        findViewById(R.id.btnSpinLeft).setOnClickListener(v -> send(0x06));
        findViewById(R.id.btnSpinRight).setOnClickListener(v -> send(0x07));

        SeekBar bar = findViewById(R.id.speedBar);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                showSpeed(progress);
                if (fromUser) send(0x08 + progress);
            }

            @Override
            public void onStartTrackingTouch(SeekBar sb) { }

            @Override
            public void onStopTrackingTouch(SeekBar sb) { }
        });
        showSpeed(bar.getProgress());

        loadBonded();
    }

    /** 列出系统里已经配对过的设备（HC-05 要先在系统设置里配对，PIN 一般是 1234 或 0000） */
    private void loadBonded() {
        listAdapter.clear();
        devices.clear();

        if (adapter == null) return;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                && checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)
                != PackageManager.PERMISSION_GRANTED) {
            status.setText("请先允许蓝牙权限");
            return;
        }

        Set<BluetoothDevice> bonded = adapter.getBondedDevices();
        if (bonded == null || bonded.isEmpty()) {
            status.setText("没有已配对设备：请到「设置-蓝牙」里先配对 HC-05/HC-06");
            return;
        }
        for (BluetoothDevice d : bonded) {
            devices.add(d);
            listAdapter.add(d.getName() + "   " + d.getAddress());
        }
        listAdapter.notifyDataSetChanged();
        status.setText("已配对 " + devices.size() + " 个设备，点一下连接");
    }

    private void connect(BluetoothDevice dev) {
        status.setText("正在连接 " + dev.getName() + " …");
        final BluetoothDevice target = dev;
        new Thread(() -> {
            try {
                closeQuietly();
                socket = target.createRfcommSocketToServiceRecord(SPP_UUID);
                if (adapter.isDiscovering()) adapter.cancelDiscovery();
                socket.connect();
                out = socket.getOutputStream();
                runOnUiThread(() -> status.setText("已连接：" + target.getName() + "  可以开车了"));
            } catch (Exception e) {
                runOnUiThread(() -> status.setText("连接失败：" + e.getMessage()));
            }
        }).start();
    }

    private void send(int cmd) {
        if (out == null) {
            status.setText("还没连接蓝牙模块，先在上面点设备连接");
            return;
        }
        try {
            out.write(cmd);
            out.flush();
        } catch (IOException e) {
            status.setText("发送失败：" + e.getMessage());
        }
    }

    private void showSpeed(int progress) {
        int duty = (progress == 0) ? 1 : (progress << 2);   // 1,4,8,12,16,20,24,28
        int pct = duty * 100 / 32;
        speedText.setText("速度：" + (progress + 1) + " 档（" + pct + "%）");
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        loadBonded();
    }

    private void closeQuietly() {
        try { if (socket != null) socket.close(); } catch (IOException ignored) { }
        socket = null;
        out = null;
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        closeQuietly();
    }
}
