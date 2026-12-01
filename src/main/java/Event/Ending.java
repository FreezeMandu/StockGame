package Event;

import javax.swing.*;
import java.awt.*;
import java.io.File;

public class Ending extends JPanel {

    public Ending() {

        setLayout(new BorderLayout());

        // 그림을 표시할 JLabel
        JLabel imageLabel = new JLabel();
        imageLabel.setHorizontalAlignment(JLabel.CENTER);

        // 엔딩 이미지 불러오기
        File imageFile = new File("event/ending.jpg");

        if (imageFile.exists()) {

            ImageIcon icon = new ImageIcon(imageFile.getPath());

            // 이미지 크기 조절
            Image image = icon.getImage().getScaledInstance(
                    700, 400, Image.SCALE_SMOOTH
            );

            imageLabel.setIcon(new ImageIcon(image));

        } else {
            imageLabel.setText("엔딩 이미지를 찾을 수 없습니다.");
            imageLabel.setForeground(Color.BLACK);
        }

        // 엔딩 문장
        JLabel textLabel = new JLabel(
                "<html><center>"
        		+ "<br>"
                + "당신은 오랜 근무 끝에 자산운용 회사의 CEO가 되었습니다.<br>"
                + "게임을 클리어 하셨습니다!"
                + "</center></html>"
        );

        textLabel.setForeground(Color.BLACK);
        textLabel.setFont(new Font("맑은 고딕", Font.BOLD, 20));
        textLabel.setHorizontalAlignment(JLabel.CENTER);

        // 게임종료 버튼
        JButton nextButton = new JButton("게임 종료");
        nextButton.setFont(new Font("맑은 고딕", Font.BOLD, 20));
        nextButton.setPreferredSize(new Dimension(200, 50));
        nextButton.addActionListener(e -> {
        	System.exit(0);
        });

        // 버튼 패널
        JPanel buttonPanel = new JPanel();
        buttonPanel.add(nextButton);

        // 화면 배치
        add(imageLabel, BorderLayout.CENTER);
        add(textLabel, BorderLayout.NORTH);
        add(buttonPanel, BorderLayout.SOUTH);
    }
}