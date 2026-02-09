package com.ggdog;

import javax.sound.midi.*;
import java.io.*;
import java.net.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

public class MidiClient {
    private String serverAddress = "127.0.0.1";
    private int port = 12345;
    private Socket socket;
    private DataOutputStream out;  // 改用DataOutputStream

    public MidiClient() {}

    public MidiClient(String serverAddress, int port) {
        this.serverAddress = serverAddress;
        this.port = port;
    }

    public void connect() throws IOException {
        socket = new Socket(serverAddress, port);
        out = new DataOutputStream(socket.getOutputStream());
        System.out.println("已连接到MIDI服务器: " + serverAddress + ":" + port);
    }

    public void startListening() throws MidiUnavailableException {
        MidiDevice.Info[] deviceInfos = MidiSystem.getMidiDeviceInfo();
        List<MidiDevice.Info> inputDevices = new ArrayList<>();

        System.out.println("\n发现的MIDI设备:");
        for (int i = 0; i < deviceInfos.length; i++) {
            MidiDevice.Info info = deviceInfos[i];
            try {
                MidiDevice device = MidiSystem.getMidiDevice(info);
                if (device.getMaxTransmitters() != 0) {
                    inputDevices.add(info);
                    System.out.println("[" + (inputDevices.size() - 1) + "] 输入设备: " + info.getName() + " - " + info.getDescription());
                } else {
                    System.out.println("[-] 输出设备: " + info.getName() + " - " + info.getDescription());
                }
            } catch (MidiUnavailableException e) {
                System.out.println("[-] 不可用设备: " + info.getName() + " - " + e.getMessage());
            }
        }

        if (inputDevices.isEmpty()) {
            System.out.println("\n未找到可用的MIDI输入设备，请检查设备连接");
            return;
        }

        Scanner scanner = new Scanner(System.in);
        int selectedIndex = -1;
        while (selectedIndex < 0 || selectedIndex >= inputDevices.size()) {
            System.out.print("\n请输入要使用的设备序号 (0-" + (inputDevices.size() - 1) + "): ");
            try {
                selectedIndex = Integer.parseInt(scanner.nextLine().trim());
            } catch (NumberFormatException e) {
                System.out.println("请输入有效的数字");
            }
        }
        scanner.close();

        MidiDevice.Info selectedInfo = inputDevices.get(selectedIndex);
        try {
            MidiDevice device = MidiSystem.getMidiDevice(selectedInfo);

            // 确保设备未被占用
            if (device.isOpen()) {
                System.out.println("设备已打开，尝试重新打开...");
                device.close();
            }

            device.open();
            System.out.println("\n已打开MIDI设备: " + selectedInfo.getName());

            Transmitter transmitter = device.getTransmitter();
            transmitter.setReceiver(new RemoteReceiver());

            System.out.println("正在监听MIDI输入... (按Ctrl+C退出)");

            // 保持程序运行
            try {
                Thread.currentThread().join();
            } catch (InterruptedException e) {
                System.out.println("程序被中断");
            }

            device.close();
        } catch (MidiUnavailableException e) {
            System.out.println("无法打开选中的MIDI设备: " + e.getMessage());
            System.out.println("尝试以管理员身份运行程序，或检查设备是否被其他程序占用");
        }
    }

    // 自定义接收器，使用字节数组传输
    private class RemoteReceiver implements Receiver {
        @Override
        public void send(MidiMessage message, long timeStamp) {
            try {
                if (out != null && socket != null && !socket.isClosed()) {
                    // 获取MIDI消息的字节数组
                    byte[] messageData = message.getMessage();

                    // 先发送数据长度，再发送数据，最后发送时间戳
                    out.writeInt(messageData.length);
                    out.write(messageData);
                    out.writeLong(timeStamp);
                    out.flush();

                    System.out.println("发送MIDI消息: " + arrayToString(messageData));
                }
            } catch (IOException e) {
                System.err.println("发送MIDI消息失败: " + e.getMessage());
                // 尝试重新连接
                try {
                    closeConnection();
                    System.out.println("尝试重新连接...");
                    connect();
                } catch (IOException re) {
                    System.err.println("重新连接失败: " + re.getMessage());
                }
            }
        }

        // 辅助方法：将字节数组转换为可读性更好的字符串
        private String arrayToString(byte[] array) {
            StringBuilder sb = new StringBuilder();
            sb.append("[");
            for (int i = 0; i < array.length; i++) {
                sb.append(array[i]);
                if (i < array.length - 1) {
                    sb.append(", ");
                }
            }
            sb.append("]");
            return sb.toString();
        }

        @Override
        public void close() {}
    }

    private void closeConnection() throws IOException {
        if (out != null) {
            out.close();
        }
        if (socket != null && !socket.isClosed()) {
            socket.close();
        }
    }

    public void close() throws IOException {
        closeConnection();
        System.out.println("已断开与服务器的连接");
    }

    public static void main(String[] args) {
        try {
            MidiClient client = new MidiClient();
            client.connect();
            client.startListening();
            client.close();
        } catch (Exception e) {
            System.err.println("客户端错误: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
