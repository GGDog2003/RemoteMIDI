package com.ggdog.remotemidi.Server;

import javax.sound.midi.*;
import java.io.DataInputStream;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class MidiServer {
    private int port;
    private ServerSocket serverSocket;
    private Receiver virtualReceiver;
    private Consumer<String> logCallback; // 日志回调
    private List<Socket> clientSockets = new ArrayList<>(); // 已连接的客户端
    private boolean isRunning = false;

    // 构造器：传入端口和日志回调
    public MidiServer(int port, Consumer<String> logCallback) {
        this.port = port;
        this.logCallback = logCallback;
    }

    // 启动服务器（纯逻辑，无CUI）
    public void start() throws IOException, MidiUnavailableException {
        if (isRunning) return;
        isRunning = true;
        initVirtualMidiDevice(); // 初始化虚拟设备

        serverSocket = new ServerSocket(port);
        logCallback.accept("MIDI服务器已启动，等待连接...（端口：" + port + "）");

        // 异步监听客户端连接（避免阻塞GUI）
        new Thread(() -> {
            try {
                while (isRunning) {
                    Socket clientSocket = serverSocket.accept();
                    clientSockets.add(clientSocket);
                    logCallback.accept("客户端已连接: " + clientSocket.getInetAddress());
                    new Thread(() -> handleClientData(clientSocket)).start();
                }
            } catch (IOException e) {
                if (isRunning) { // 非主动停止的异常才打印
                    logCallback.accept("服务器监听错误: " + e.getMessage());
                }
            }
        }).start();
    }

    // 停止服务器（纯逻辑）
    public void stop() throws IOException {
        isRunning = false;
        // 关闭所有客户端连接
        for (Socket socket : clientSockets) {
            if (!socket.isClosed()) socket.close();
        }
        // 关闭服务器Socket
        if (serverSocket != null && !serverSocket.isClosed()) {
            serverSocket.close();
        }
        // 关闭虚拟MIDI设备
        if (virtualReceiver != null) {
            virtualReceiver.close();
        }
        logCallback.accept("服务器已停止");
    }

    // 初始化虚拟MIDI设备（无修改，仅日志改为回调）
    private void initVirtualMidiDevice() throws MidiUnavailableException {
        logCallback.accept("正在初始化虚拟MIDI设备...");
        MidiDevice.Info[] allDevices = MidiSystem.getMidiDeviceInfo();

        for (MidiDevice.Info deviceInfo : allDevices) {
            String deviceName = deviceInfo.getName();
            if (deviceName.contains("loopMIDI")) {
                logCallback.accept("已找到loopMIDI虚拟端口：" + deviceName);
                try {
                    MidiDevice virtualDevice = MidiSystem.getMidiDevice(deviceInfo);
                    if (virtualDevice.getMaxReceivers() != 0) {
                        virtualDevice.open();
                        virtualReceiver = virtualDevice.getReceiver();
                        logCallback.accept("成功初始化虚拟MIDI设备：" + deviceName);
                        return;
                    }
                } catch (MidiUnavailableException e) {
                    logCallback.accept("跳过不可用设备：" + deviceName);
                }
                break;
            }
        }

        // 兜底方案
        Synthesizer defaultSynth = MidiSystem.getSynthesizer();
        defaultSynth.open();
        virtualReceiver = defaultSynth.getReceiver();
        logCallback.accept("未找到loopMIDI，使用系统默认合成器");
    }

    // 处理客户端数据（无修改，仅日志改为回调）
    private void handleClientData(Socket clientSocket) {
        try (DataInputStream in = new DataInputStream(clientSocket.getInputStream())) {
            while (isRunning && !clientSocket.isClosed()) {
                int midiDataLength = in.readInt();
                byte[] midiData = new byte[midiDataLength];
                in.readFully(midiData);
                long timeStamp = in.readLong();

                if (virtualReceiver != null) {
                    MidiMessage midiMsg = new ShortMessage();
                    if (midiDataLength == 1) {
                        ((ShortMessage) midiMsg).setMessage(midiData[0]);
                    } else if (midiDataLength == 2) {
                        ((ShortMessage) midiMsg).setMessage(midiData[0], midiData[1], 0);
                    } else if (midiDataLength == 3) {
                        ((ShortMessage) midiMsg).setMessage(midiData[0], midiData[1], midiData[2]);
                    }
                    virtualReceiver.send(midiMsg, timeStamp);
                    logCallback.accept("转发MIDI消息成功：" + Arrays.toString(midiData));
                }
            }
        } catch (IOException | InvalidMidiDataException e) {
            if (e.getMessage().contains("Connection reset")) {
                logCallback.accept("客户端主动断开连接：" + clientSocket.getInetAddress());
            } else {
                logCallback.accept("客户端数据处理错误: " + e.getMessage());
            }
        } finally {
            try {
                if (!clientSocket.isClosed()) clientSocket.close();
            } catch (IOException e) {
                logCallback.accept("关闭客户端连接失败: " + e.getMessage());
            }
        }
    }

    public boolean isRunning() {
        return isRunning;
    }
}