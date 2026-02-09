package com.ggdog.remotemidi.GUI;

import com.formdev.flatlaf.intellijthemes.FlatOneDarkIJTheme;
import com.ggdog.remotemidi.Client.MidiClient;
import javax.sound.midi.MidiDevice;
import javax.swing.*;
import java.awt.*;
import java.util.List;

public class ClientGUI extends JFrame {
    private JTextField serverIpField;
    private JTextField serverPortField;
    private JComboBox<MidiDevice.Info> deviceComboBox; // MIDI设备选择下拉框
    private JButton connectButton;
    private JButton disconnectButton;
    private JTextArea logArea;
    private MidiClient midiClient;

    public ClientGUI() {
        initializeComponents();
        setupLayout();
        setupEventHandlers();
        loadMidiDevices(); // 加载设备列表（调用业务类API）
    }

    // 仅初始化界面组件（无逻辑）
    private void initializeComponents() {
        setTitle("MIDI客户端");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(500, 400);
        setLocationRelativeTo(null);
        serverIpField = new JTextField("127.0.0.1");
        serverPortField = new JTextField("12345");
        deviceComboBox = new JComboBox<>();
        connectButton = new JButton("连接并开始发送");
        disconnectButton = new JButton("断开连接");
        disconnectButton.setEnabled(false);

        logArea = new JTextArea();
        logArea.setEditable(false);
        logArea.setFont(new Font("微软雅黑", Font.PLAIN, 11));
        logArea.setBackground(Color.BLACK);
        logArea.setForeground(Color.GREEN);
    }

    // 仅布局（无逻辑）
    private void setupLayout() {
        setLayout(new BorderLayout(10, 10));

        // 标题
        JLabel titleLabel = new JLabel("MIDI客户端配置", JLabel.CENTER);
        titleLabel.setFont(new Font("微软雅黑", Font.BOLD, 16));
        add(titleLabel, BorderLayout.NORTH);

        // 配置面板
        JPanel configPanel = new JPanel(new GridBagLayout());
        configPanel.setBorder(BorderFactory.createTitledBorder("连接配置"));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);

        // 服务器IP
        gbc.gridx = 0; gbc.gridy = 0;
        configPanel.add(new JLabel("服务器IP:"), gbc);
        gbc.gridx = 1; gbc.gridy = 0;
        configPanel.add(serverIpField, gbc);

        // 服务器端口
        gbc.gridx = 0; gbc.gridy = 1;
        configPanel.add(new JLabel("端口:"), gbc);
        gbc.gridx = 1; gbc.gridy = 1;
        configPanel.add(serverPortField, gbc);

        // MIDI设备选择
        gbc.gridx = 0; gbc.gridy = 2;
        configPanel.add(new JLabel("MIDI设备:"), gbc);
        gbc.gridx = 1; gbc.gridy = 2;
        configPanel.add(deviceComboBox, gbc);

        // 按钮
        JPanel buttonPanel = new JPanel(new FlowLayout());
        buttonPanel.add(connectButton);
        buttonPanel.add(disconnectButton);
        gbc.gridx = 0; gbc.gridy = 3;
        gbc.gridwidth = 2;
        configPanel.add(buttonPanel, gbc);

        // 日志面板
        JPanel logPanel = new JPanel(new BorderLayout());
        logPanel.setBorder(BorderFactory.createTitledBorder("运行日志"));
        JScrollPane logScrollPane = new JScrollPane(logArea);
        logScrollPane.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_ALWAYS);
        logPanel.add(logScrollPane, BorderLayout.CENTER);

        // 主布局
        JSplitPane splitPane = new JSplitPane(JSplitPane.VERTICAL_SPLIT, configPanel, logPanel);
        splitPane.setDividerLocation(180);
        splitPane.setResizeWeight(0.3);
        add(splitPane, BorderLayout.CENTER);
    }

    // 加载MIDI设备（调用业务类API）
    private void loadMidiDevices() {
        // 初始化临时MidiClient获取设备列表
        MidiClient tempClient = new MidiClient(this::appendLog);
        List<MidiDevice.Info> devices = tempClient.getAvailableMidiDevices();
        for (MidiDevice.Info device : devices) {
            deviceComboBox.addItem(device);
        }
        if (devices.isEmpty()) {
            appendLog("未找到可用的MIDI输入设备");
            connectButton.setEnabled(false);
        }
    }

    // 事件处理（仅调用业务类API，无核心逻辑）
    private void setupEventHandlers() {
        // 连接按钮
        connectButton.addActionListener(e -> {
            try {
                String ip = serverIpField.getText().trim();
                int port = Integer.parseInt(serverPortField.getText().trim());
                MidiDevice.Info selectedDevice = (MidiDevice.Info) deviceComboBox.getSelectedItem();

                // 初始化业务类（传入日志回调）
                midiClient = new MidiClient(ip, port, this::appendLog);
                midiClient.connect(); // 调用业务类连接方法
                midiClient.selectMidiDevice(selectedDevice); // 调用业务类选择设备方法
                midiClient.startListening(); // 调用业务类开始监听方法

                // 更新界面状态
                connectButton.setEnabled(false);
                disconnectButton.setEnabled(true);
                serverIpField.setEditable(false);
                serverPortField.setEditable(false);
                deviceComboBox.setEnabled(false);
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "连接失败: " + ex.getMessage(), "错误", JOptionPane.ERROR_MESSAGE);
                appendLog("连接失败: " + ex.getMessage());
            }
        });

        // 断开按钮
        disconnectButton.addActionListener(e -> {
            try {
                if (midiClient != null) {
                    midiClient.close(); // 调用业务类关闭方法
                }
                // 更新界面状态
                connectButton.setEnabled(true);
                disconnectButton.setEnabled(false);
                serverIpField.setEditable(true);
                serverPortField.setEditable(true);
                deviceComboBox.setEnabled(true);
            } catch (Exception ex) {
                appendLog("断开连接出错: " + ex.getMessage());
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

    // 窗口关闭时断开连接
    @Override
    public void dispose() {
        try {
            if (midiClient != null) midiClient.close();
        } catch (Exception e) {
            appendLog("关闭窗口时出错: " + e.getMessage());
        }
        super.dispose();
    }

    public static void main(String[] args) {
        FlatOneDarkIJTheme.setup();
        // Swing组件需要在事件调度线程中运行
        SwingUtilities.invokeLater(() -> {
            ClientGUI clientGUI=new ClientGUI();
            clientGUI.setVisible(true); // 显示窗口
        });
    }
}