package com.ggdog.remotemidi.GUI;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.themes.FlatMacDarkLaf;


import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;

public class Welcome extends JFrame {
    private JRadioButton serverRadio;
    private JRadioButton clientRadio;
    private ButtonGroup roleGroup;
    
    public Welcome() {
        initializeComponents();
        setupLayout();
        setupEventHandlers();
    }
    
    private void initializeComponents() {
        setTitle("Remote MIDI Controller");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(400, 200);
        setLocationRelativeTo(null);
        
        // 创建单选按钮
        serverRadio = new JRadioButton("服务器模式", true);
        clientRadio = new JRadioButton("客户端模式");
        
        // 创建按钮组
        roleGroup = new ButtonGroup();
        roleGroup.add(serverRadio);
        roleGroup.add(clientRadio);
    }
    
    private void setupLayout() {
        setLayout(new BorderLayout());
        
        // 标题面板
        JPanel titlePanel = new JPanel();
        JLabel titleLabel = new JLabel("请选择运行模式");
        titleLabel.setFont(new Font("微软雅黑", Font.BOLD, 16));
        titlePanel.add(titleLabel);
        
        // 选项面板
        JPanel optionPanel = new JPanel(new GridLayout(2, 1, 5, 10));
        optionPanel.setBorder(BorderFactory.createEmptyBorder(20, 50, 20, 50));
        
        optionPanel.add(serverRadio);
        optionPanel.add(clientRadio);
        
        // 按钮面板
        JPanel buttonPanel = new JPanel();
        JButton confirmButton = new JButton("确定");
        JButton cancelButton = new JButton("取消");
        
        buttonPanel.add(confirmButton);
        buttonPanel.add(cancelButton);
        
        // 添加到主面板
        add(titlePanel, BorderLayout.NORTH);
        add(optionPanel, BorderLayout.CENTER);
        add(buttonPanel, BorderLayout.SOUTH);
        
        // 设置事件处理器
        confirmButton.addActionListener(e -> {
            if (serverRadio.isSelected()) {
                new ServerGUI().setVisible(true);
                this.dispose();
            } else if (clientRadio.isSelected()) {
                new ClientGUI().setVisible(true);
                this.dispose();
            }
        });
        
        cancelButton.addActionListener(e -> System.exit(0));
    }
    
    private void setupEventHandlers() {
        // 可以在这里添加更多的事件处理逻辑
    }
    
    public static void main(String[] args) {
        FlatMacDarkLaf.setup();
        // Swing组件需要在事件调度线程中运行
        SwingUtilities.invokeLater(() -> {
            Welcome welcome=new Welcome();
            welcome.setVisible(true); // 显示窗口
        });
    }
}
