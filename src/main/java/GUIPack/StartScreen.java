package GUIPack;

import javax.swing.*;

public class StartScreen extends JPanel {

    public StartScreen(Runnable startAction) {

        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));

        // 제목
        JLabel title = new JLabel("Stock Game");
        title.setAlignmentX(0.5f);
        title.setFont(title.getFont().deriveFont(50f));
        

        // 메뉴 제목
        JLabel menuTitle = new JLabel("MENU");
        menuTitle.setAlignmentX(0.5f);

        // 버튼 생성
        JButton startButton = new JButton("게임 시작");
        JButton recordButton = new JButton("저장");
        JButton exitButton = new JButton("종료하기");

        startButton.setAlignmentX(0.5f);
        recordButton.setAlignmentX(0.5f);
        exitButton.setAlignmentX(0.5f);

        // 게임 시작
        startButton.addActionListener(e -> {
            startAction.run();
        });


        // 저장
        recordButton.addActionListener(e -> {
            JOptionPane.showMessageDialog(
                this,
                "저장 기능은 추후 추가할 예정입니다.",
                "저장",
                JOptionPane.INFORMATION_MESSAGE
            );
        });

        // 종료
        exitButton.addActionListener(e -> {
            System.exit(0);
        });

        // 화면 배치
        add(Box.createVerticalGlue());

        add(title);
        add(Box.createVerticalStrut(15));

        add(menuTitle);
        add(Box.createVerticalStrut(20));

        add(startButton);
        add(Box.createVerticalStrut(10));

        add(recordButton);
        add(Box.createVerticalStrut(10));

        add(exitButton);

        add(Box.createVerticalStrut(30));

        add(Box.createVerticalGlue());
    }
}
