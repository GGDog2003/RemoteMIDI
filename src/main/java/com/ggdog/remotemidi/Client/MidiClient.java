package com.ggdog.remotemidi.Client;

import javax.sound.midi.*;
import java.io.*;
import java.net.*;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class MidiClient {
    private String serverAddress = "127.0.0.1";
    private int port = 12345;
    private Socket socket;
    private DataOutputStream out;
    private MidiDevice selectedDevice; // 选中的MIDI设备
    private Consumer<String> logCallback; // 日志回调（给GUI传日志）
    private Consumer<List<MidiDevice.Info>> deviceListCallback; // 设备列表回调

    // 构造器：支持传入日志回调
    public MidiClient(Consumer<String> logCallback) {
        this.logCallback = logCallback;
    }

    public MidiClient(String serverAddress, int port, Consumer<String> logCallback) {
        this.serverAddress = serverAddress;
        this.port = port;
        this.logCallback = logCallback;
    }

    // 连接服务器（纯逻辑，无CUI）
    public void connect() throws IOException {
        socket = new Socket(serverAddress, port);
        out = new DataOutputStream(socket.getOutputStream());
        logCallback.accept("已连接到MIDI服务器: " + serverAddress + ":" + port);
    }

    // 获取所有可用MIDI输入设备（供GUI展示设备列表）
    public List<MidiDevice.Info> getAvailableMidiDevices() {
        List<MidiDevice.Info> inputDevices = new ArrayList<>();
        MidiDevice.Info[] deviceInfos = MidiSystem.getMidiDeviceInfo();

        for (MidiDevice.Info info : deviceInfos) {
            try {
                MidiDevice device = MidiSystem.getMidiDevice(info);
                if (device.getMaxTransmitters() != 0) {
                    inputDevices.add(info);
                    logCallback.accept("发现输入设备: " + info.getName() + " - " + info.getDescription());
                }
            } catch (MidiUnavailableException e) {
                logCallback.accept("不可用设备: " + info.getName() + " - " + e.getMessage());
            }
        }
        return inputDevices;
    }

    // 选择MIDI设备（由GUI传入选中的设备，无CUI输入）
    public void selectMidiDevice(MidiDevice.Info deviceInfo) throws MidiUnavailableException {
        if (selectedDevice != null && selectedDevice.isOpen()) {
            selectedDevice.close();
        }
        selectedDevice = MidiSystem.getMidiDevice(deviceInfo);
        selectedDevice.open();
        logCallback.accept("已打开MIDI设备: " + deviceInfo.getName());
    }

    // 开始监听（纯逻辑，无CUI）
    public void startListening() throws MidiUnavailableException {
        if (selectedDevice == null) {
            throw new MidiUnavailableException("未选择MIDI设备");
        }
        Transmitter transmitter = selectedDevice.getTransmitter();
        transmitter.setReceiver(new RemoteReceiver());
        logCallback.accept("正在监听MIDI输入...");
    }

    // 关闭连接（纯逻辑）
    public void close() throws IOException {
        if (out != null) out.close();
        if (socket != null && !socket.isClosed()) socket.close();
        if (selectedDevice != null && selectedDevice.isOpen()) selectedDevice.close();
        logCallback.accept("已断开与服务器的连接");
    }

    // 内部接收器（无修改）
    private class RemoteReceiver implements Receiver {
        @Override
        public void send(MidiMessage message, long timeStamp) {
            try {
                if (out != null && socket != null && !socket.isClosed()) {
                    byte[] messageData = message.getMessage();
                    out.writeInt(messageData.length);
                    out.write(messageData);
                    out.writeLong(timeStamp);
                    out.flush();
                    logCallback.accept("发送MIDI消息: " + arrayToString(messageData));
                }
            } catch (IOException e) {
                logCallback.accept("发送MIDI消息失败: " + e.getMessage());
                try {
                    close();
                    logCallback.accept("尝试重新连接...");
                    connect();
                } catch (IOException re) {
                    logCallback.accept("重新连接失败: " + re.getMessage());
                }
            }
        }

        private String arrayToString(byte[] array) {
            StringBuilder sb = new StringBuilder();
            sb.append("[");
            for (int i = 0; i < array.length; i++) {
                sb.append(array[i]);
                if (i < array.length - 1) sb.append(", ");
            }
            sb.append("]");
            return sb.toString();
        }

        @Override
        public void close() {}
    }

    // Getter/Setter（供GUI设置参数）
    public void setServerAddress(String serverAddress) {
        this.serverAddress = serverAddress;
    }

    public void setPort(int port) {
        this.port = port;
    }
}