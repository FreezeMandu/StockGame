package Event;

import javax.swing.*;
import java.awt.*;
import java.io.File;

public class Gameover extends JPanel {

    public Gameover(Runnable nextAction) {

        setLayout(new BorderLayout());

        // 그림을 표시할 JLabel
        JLabel imageLabel = new JLabel();
        imageLabel.setHorizontalAlignment(JLabel.CENTER);

        // 게임오버 이미지 불러오기
        File imageFile = new File("event/gameover.jpg");

        if (imageFile.exists()) {

            ImageIcon icon = new ImageIcon(imageFile.getPath());

            // 이미지 크기 조절
            Image image = icon.getImage().getScaledInstance(
                    700, 400, Image.SCALE_SMOOTH
            );

            imageLabel.setIcon(new ImageIcon(image));

        } else {
            imageLabel.setText("게임오버 이미지를 찾을 수 없습니다.");
            imageLabel.setForeground(Color.BLACK);
        }

        // 게임오버 문장
        JLabel overLabel = new JLabel(
                "<html><center>"
                + "GAME OVER"
                + "</center></html>"
        );
        overLabel.setForeground(Color.BLACK);
        overLabel.setFont(new Font("맑은 고딕", Font.BOLD, 100));
        overLabel.setHorizontalAlignment(JLabel.CENTER);
        
        JLabel textLabel = new JLabel(
                "<html><center>"
        		+ "<br>"
                + "당신은 펀드에 실패하여 정리해고를 당했습니다."
                + "</center></html>"
        );
        textLabel.setForeground(Color.BLACK);
        textLabel.setFont(new Font("맑은 고딕", Font.BOLD, 20));
        textLabel.setHorizontalAlignment(JLabel.CENTER);

        // 메인메뉴 버튼
        JButton nextButton = new JButton("메인 메뉴");
        nextButton.setFont(new Font("맑은 고딕", Font.BOLD, 20));
        nextButton.setPreferredSize(new Dimension(200, 50));
        nextButton.addActionListener(e -> {
            nextAction.run();
        });

        // 버튼 패널
        JPanel buttonPanel = new JPanel();
        buttonPanel.add(nextButton);

        // 화면 배치
        add(imageLabel, BorderLayout.CENTER);
        add(overLabel, BorderLayout.NORTH);
        add(textLabel, BorderLayout.NORTH);
        add(buttonPanel, BorderLayout.SOUTH);
    }
}