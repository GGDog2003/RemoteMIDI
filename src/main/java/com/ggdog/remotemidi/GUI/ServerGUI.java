package com.ggdog.remotemidi.GUI;

import com.formdev.flatlaf.intellijthemes.FlatOneDarkIJTheme;
import com.ggdog.remotemidi.Server.MidiServer;
import javax.swing.*;
import java.awt.*;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.util.Enumeration;

public class ServerGUI extends JFrame {
    private JTextArea ipTextArea;
    private JTextField portField;
    private JButton startButton;
    private JButton stopButton;
    private JTextArea logArea; // 日志展示区
    private MidiServer midiServer;

    public ServerGUI() {
        initializeComponents();
        setupLayout();
        loadNetworkInterfaces(); // 加载IP（仅界面数据）
    }

    // 仅初始化界面组件
    private void initializeComponents() {
        setTitle("MIDI服务器");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(500, 400);
        setLocationRelativeTo(null);

        ipTextArea = new JTextArea();
        ipTextArea.setEditable(false);
        ipTextArea.setFont(new Font("微软雅黑", Font.PLAIN, 12));

        portField = new JTextField("12345", 10);
        portField.setHorizontalAlignment(JTextField.CENTER);

        startButton = new JButton("启动服务器");
        stopButton = new JButton("停止服务器");
        stopButton.setEnabled(false);

        // 关键修改1：日志框恢复默认样式，移除黑底绿字
        logArea = new JTextArea();
        logArea.setEditable(false);
        logArea.setFont(new Font("微软雅黑", Font.PLAIN, 11));
        // 移除背景色和前景色设置，使用系统默认样式
        // 保留换行优化，避免中文截断
        logArea.setLineWrap(true);
        logArea.setWrapStyleWord(true);
    }

    // 仅布局（核心修改：将左右拆分改为上下拆分）
    private void setupLayout() {
        setLayout(new BorderLayout(10, 10));

        // 标题
        JLabel titleLabel = new JLabel("MIDI服务器配置", JLabel.CENTER);
        titleLabel.setFont(new Font("微软雅黑", Font.BOLD, 16));
        add(titleLabel, BorderLayout.NORTH);

        // 关键修改2：IP面板 + 日志面板改为上下拆分（VERTICAL_SPLIT）
        JSplitPane topSplit = new JSplitPane(JSplitPane.VERTICAL_SPLIT);
        // IP面板（上）
        JPanel ipPanel = new JPanel(new BorderLayout());
        ipPanel.setBorder(BorderFactory.createTitledBorder("本机IP地址列表"));
        ipPanel.add(new JScrollPane(ipTextArea), BorderLayout.CENTER);
        topSplit.setTopComponent(ipPanel); // 放在上方

        // 日志面板（下）
        JPanel logPanel = new JPanel(new BorderLayout());
        logPanel.setBorder(BorderFactory.createTitledBorder("运行日志"));
        logPanel.add(new JScrollPane(logArea), BorderLayout.CENTER);
        topSplit.setBottomComponent(logPanel); // 放在下方
        topSplit.setDividerLocation(150); // 设置上下拆分的分隔线位置
        topSplit.setResizeWeight(0.4); // 调整IP面板占比
        add(topSplit, BorderLayout.CENTER);

        // 控制面板（底部）
        JPanel controlPanel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);

        gbc.gridx = 0; gbc.gridy = 0;
        controlPanel.add(new JLabel("监听端口:"), gbc);
        gbc.gridx = 1; gbc.gridy = 0;
        controlPanel.add(portField, gbc);

        JPanel buttonPanel = new JPanel(new FlowLayout());
        buttonPanel.add(startButton);
        buttonPanel.add(stopButton);
        gbc.gridx = 0; gbc.gridy = 1;
        gbc.gridwidth = 2;
        controlPanel.add(buttonPanel, gbc);

        add(controlPanel, BorderLayout.SOUTH);

        // 事件处理（仅调用业务类API）
        setupEventHandlers();
    }

    // 加载IP（仅界面数据，无逻辑）
    private void loadNetworkInterfaces() {
        StringBuilder ipInfo = new StringBuilder();
        try {
            Enumeration<NetworkInterface> networkInterfaces = NetworkInterface.getNetworkInterfaces();
            while (networkInterfaces.hasMoreElements()) {
                NetworkInterface ni = networkInterfaces.nextElement();
                if (ni.isUp() && !ni.isLoopback()) {
                    Enumeration<InetAddress> addresses = ni.getInetAddresses();
                    while (addresses.hasMoreElements()) {
                        InetAddress addr = addresses.nextElement();
                        if (addr instanceof java.net.Inet4Address) {
                            ipInfo.append(ni.getDisplayName()).append(": ")
                                    .append(addr.getHostAddress()).append("\n");
                        }
                    }
                }
            }
        } catch (SocketException e) {
            ipInfo.append("获取网络接口信息失败: ").append(e.getMessage());
        }
        ipTextArea.setText(ipInfo.length() == 0 ? "未找到可用的网络接口" : ipInfo.toString());
    }

    // 事件处理（仅调用业务类API）
    private void setupEventHandlers() {
        // 启动服务器
        startButton.addActionListener(e -> {
            try {
                int port = Integer.parseInt(portField.getText().trim());
                if (port < 1 || port > 65535) {
                    JOptionPane.showMessageDialog(this, "端口号必须在1-65535之间", "错误", JOptionPane.ERROR_MESSAGE);
                    return;
                }

                // 初始化业务类（传入日志回调）
                midiServer = new MidiServer(port, this::appendLog);
                midiServer.start(); // 调用业务类启动方法

                // 更新界面状态
                startButton.setEnabled(false);
                stopButton.setEnabled(true);
                portField.setEditable(false);
                appendLog("服务器启动成功，端口：" + port);
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "服务器启动失败: " + ex.getMessage(), "错误", JOptionPane.ERROR_MESSAGE);
                appendLog("服务器启动失败: " + ex.getMessage());
            }
        });

        // 停止服务器
        stopButton.addActionListener(e -> {
            try {
                if (midiServer != null && midiServer.isRunning()) {
                    midiServer.stop(); // 调用业务类停止方法
                }
                // 更新界面状态
                startButton.setEnabled(true);
                stopButton.setEnabled(false);
                portField.setEditable(true);
            } catch (Exception ex) {
                appendLog("停止服务器出错: " + ex.getMessage());
            }
        });
    }

    // 日志展示（仅界面操作）
    private void appendLog(String message) {
        SwingUtilities.invokeLater(() -> {
            logArea.append("[" + java.time.LocalTime.now().toString().substring(0, 8) + "] " + message + "\n");
            logArea.setCaretPosition(logArea.getDocument().getLength());
        });
    }

    // 窗口关闭时停止服务器
    @Override
    public void dispose() {
        try {
            if (midiServer != null && midiServer.isRunning()) {
                midiServer.stop();
            }
        } catch (Exception e) {
            appendLog("关闭窗口时出错: " + e.getMessage());
        }
        super.dispose();
    }

    public static void main(String[] args) {
        FlatOneDarkIJTheme.setup();
        // Swing组件需要在事件调度线程中运行
        SwingUtilities.invokeLater(() -> {
            ServerGUI serverGUI=new ServerGUI();
            serverGUI.setVisible(true); // 显示窗口
        });
    }
}