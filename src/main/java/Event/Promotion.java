
package Event;

import javax.swing.*;
import java.awt.*;
import java.io.File;

public class Promotion extends JPanel {
    public Promotion(Runnable nextAction, String rankName) {
        setLayout(new BorderLayout());

        // 그림을 표시할 JLabel
        JLabel imageLabel = new JLabel();
        imageLabel.setHorizontalAlignment(JLabel.CENTER);

        // 승진 이미지 불러오기
        File imageFile = new File("event/promotion.jpg");

        if (imageFile.exists()) {

            ImageIcon icon = new ImageIcon(imageFile.getPath());

            // 이미지 크기 조절
            Image image = icon.getImage().getScaledInstance(
                    700, 400, Image.SCALE_SMOOTH
            );

            imageLabel.setIcon(new ImageIcon(image));

        } else {
            imageLabel.setText("승진 이미지를 찾을 수 없습니다.");
            imageLabel.setForeground(Color.BLACK);
        }
        
        // 승진 시 문장
        JLabel textLabel;
        if (rankName.equals("대리")) {
            textLabel = new JLabel(
                "<html><center>"
                + "<br>"
                + rankName + "로 승진하셨습니다!"
                + "</center></html>"
            );
        }
        else {
            textLabel = new JLabel(
                "<html><center>"
                + "<br>"
                + rankName + "으로 승진하셨습니다!"
                + "</center></html>"
            );
        }
        textLabel.setForeground(Color.BLACK);
        textLabel.setFont(new Font("맑은 고딕", Font.BOLD, 20));
        textLabel.setHorizontalAlignment(JLabel.CENTER);

        // 계속하기 버튼
        JButton nextButton = new JButton("확인");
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
        add(textLabel, BorderLayout.NORTH);
        add(buttonPanel, BorderLayout.SOUTH);
    }
}

