//package com.ggdog;
//
//import javax.sound.midi.*;
//import java.io.*;
//import java.net.*;
//
//public class MidiServer {
//    private static final int PORT = 12345;
//
//    public static void main(String[] args) {
//        try (ServerSocket serverSocket = new ServerSocket(PORT)) {
//            System.out.println("MIDI服务器已启动，等待连接...");
//
//            // 获取默认的MIDI合成器
//            Synthesizer synthesizer = MidiSystem.getSynthesizer();
//            synthesizer.open();
//            Receiver receiver = synthesizer.getReceiver();
//
//            while (true) {
//                try (Socket clientSocket = serverSocket.accept();
//                     ObjectInputStream in = new ObjectInputStream(clientSocket.getInputStream())) {
//
//                    System.out.println("客户端已连接: " + clientSocket.getInetAddress());
//
//                    // 持续接收MIDI事件
//                    while (!clientSocket.isClosed()) {
//                        try {
//                            MidiMessage message = (MidiMessage) in.readObject();
//                            int timeStamp = in.readInt();
//
//                            // 在服务器端播放接收到的MIDI事件
//                            receiver.send(message, timeStamp);
//                        } catch (EOFException e) {
//                            System.out.println("客户端断开连接");
//                            break;
//                        } catch (ClassNotFoundException e) {
//                            System.err.println("无法解析MIDI消息: " + e.getMessage());
//                        }
//                    }
//                } catch (IOException e) {
//                    System.err.println("客户端连接错误: " + e.getMessage());
//                }
//            }
//        } catch (IOException | MidiUnavailableException e) {
//            System.err.println("服务器错误: " + e.getMessage());
//        }
//    }
//}
package com.ggdog;

import javax.sound.midi.*;
import java.io.DataInputStream;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Arrays;

public class MidiServer {
    private static final int PORT = 12345;
    private static Receiver virtualReceiver; // 用于向DAW发送MIDI消息的虚拟接收器

    public static void main(String[] args) {
        try {
            // 1. 先初始化虚拟MIDI设备（必须优先执行，确保DAW能识别）
            initVirtualMidiDevice();

            // 2. 启动服务器监听客户端连接
            try (ServerSocket serverSocket = new ServerSocket(PORT)) {
                System.out.println("MIDI服务器已启动，等待连接...（端口：" + PORT + "）");

                while (true) {
                    // 接收客户端连接（循环等待，支持断开后重连）
                    Socket clientSocket = serverSocket.accept();
                    System.out.println("客户端已连接: " + clientSocket.getInetAddress());

                    // 开启独立线程处理客户端数据，避免阻塞主线程
                    new Thread(() -> handleClientData(clientSocket)).start();
                }
            }
        } catch (IOException | MidiUnavailableException e) {
            System.err.println("服务器错误: " + e.getMessage());
            e.printStackTrace();
        }
    }

    /**
     * 初始化虚拟MIDI设备（关键：让DAW识别为普通MIDI键盘）
     * 需配合loopMIDI创建的虚拟端口使用
     */
    private static void initVirtualMidiDevice() throws MidiUnavailableException {
        System.out.println("正在初始化虚拟MIDI设备...");
        MidiDevice.Info[] allDevices = MidiSystem.getMidiDeviceInfo();

        // 遍历设备，优先选择loopMIDI创建的虚拟端口（名称含"loopMIDI"）
        for (MidiDevice.Info deviceInfo : allDevices) {
            String deviceName = deviceInfo.getName();
            if (deviceName.contains("loopMIDI")) {
                System.out.println("已找到loopMIDI虚拟端口：" + deviceName);
                try {
                    MidiDevice virtualDevice = MidiSystem.getMidiDevice(deviceInfo);
                    System.out.println(virtualDevice.getMaxReceivers());
                    // 筛选"接收端"设备（服务器需向DAW发送消息，需支持Receiver）
                    if (virtualDevice.getMaxReceivers()!=0) {
                        System.out.println("虚拟设备支持接收端，开始初始化...");
                        virtualDevice.open();
                        virtualReceiver = virtualDevice.getReceiver();
                        System.out.println("成功初始化虚拟MIDI设备：" + deviceName);
                        return;
                    }else{
                        // 兜底方案：使用系统默认合成器（仅测试用，DAW需选择默认MIDI输入）
                        Synthesizer defaultSynth = MidiSystem.getSynthesizer();
                        defaultSynth.open();
                        virtualReceiver = defaultSynth.getReceiver();
                        System.out.println("未找到loopMIDI，使用系统默认合成器（需在DAW中选择默认MIDI输入）");

                    }
                } catch (MidiUnavailableException e) {
                    System.out.println("跳过不可用设备：" + deviceName);
                }
                break;
            }
        }
    }

    /**
     * 处理客户端发送的MIDI数据（字节数组格式，避免序列化问题）
     */
    private static void handleClientData(Socket clientSocket) {
        // 必须用DataInputStream，与客户端的DataOutputStream完全匹配
        try (DataInputStream in = new DataInputStream(clientSocket.getInputStream())) {
            while (!clientSocket.isClosed()) {
                // 按客户端约定的格式读取数据：长度 → 字节数组 → 时间戳
                int midiDataLength = in.readInt(); // 1. 读取MIDI消息长度
                byte[] midiData = new byte[midiDataLength];
                in.readFully(midiData); // 2. 读取完整的MIDI字节数组（避免数据截断）
                long timeStamp = in.readLong(); // 3. 读取时间戳（暂用不上，保留兼容性）

                // 将字节数组转换为MIDI消息，转发给虚拟设备（DAW会捕获）
                if (virtualReceiver != null) {
                    MidiMessage midiMsg = new ShortMessage();
                    // 根据MIDI消息长度解析（ShortMessage支持1-3字节，覆盖键盘常用信号）
                    if (midiDataLength == 1) {
                        ((ShortMessage) midiMsg).setMessage(midiData[0]);
                    } else if (midiDataLength == 2) {
                        ((ShortMessage) midiMsg).setMessage(midiData[0], midiData[1], 0);
                    } else if (midiDataLength == 3) {
                        ((ShortMessage) midiMsg).setMessage(midiData[0], midiData[1], midiData[2]);
                    }

                    // 发送到虚拟MIDI设备，DAW会接收到该信号
                        virtualReceiver.send(midiMsg, timeStamp);
                    System.out.println("转发MIDI消息成功：" + Arrays.toString(midiData));
                }
            }
        } catch (IOException | InvalidMidiDataException e) {
            // 区分正常断开和异常错误
            if (e.getMessage().contains("Connection reset")) {
                System.out.println("客户端主动断开连接：" + clientSocket.getInetAddress());
            } else {
                System.err.println("客户端数据处理错误: " + e.getMessage());
            }
        }  finally {
            // 关闭客户端连接
            try {
                if (!clientSocket.isClosed()) {
                    clientSocket.close();
                }
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }
}