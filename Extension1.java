import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public class Extension1 extends JFrame {

    private JTextField playerAField;
    private JTextField playerBField;

    private JLabel roundLabel;
    private JLabel scoreLabel;
    private JLabel resultLabel;
    private JLabel leaderboardLabel;

    private DicePanel dicePanelA;
    private DicePanel dicePanelB;

    private JButton rollButton;
    private JButton newMatchButton;

    private int round = 0;
    private int winsA = 0;
    private int winsB = 0;
    private int draws = 0;

    private String playerA = "";
    private String playerB = "";

    private Random random = new Random();

    // 使用 Factory 建立排行榜
    private Leaderboard leaderboard =
            LeaderboardFactory.createLeaderboard();

    public Extension1() {

        setTitle("雙人骰子對戰");
        setSize(760, 620);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(10, 10));

        // ===== 標題 =====
        JLabel titleLabel = new JLabel("雙人骰子對戰", JLabel.CENTER);
        titleLabel.setFont(new Font("Microsoft JhengHei", Font.BOLD, 25));
        add(titleLabel, BorderLayout.NORTH);

        // ===== 玩家名稱 =====
        JPanel namePanel = new JPanel();
        namePanel.add(new JLabel("玩家 A："));

        playerAField = new JTextField("Alice", 9);
        namePanel.add(playerAField);

        namePanel.add(new JLabel("玩家 B："));

        playerBField = new JTextField("Bob", 9);
        namePanel.add(playerBField);

        // ===== 兩顆骰子 =====
        JPanel diceContainer = new JPanel(new GridLayout(1, 2, 20, 0));

        JPanel playerAPanel = new JPanel(new BorderLayout());
        JLabel playerALabel = new JLabel("玩家 A", JLabel.CENTER);
        playerALabel.setFont(new Font("Microsoft JhengHei", Font.BOLD, 18));
        dicePanelA = new DicePanel();
        playerAPanel.add(playerALabel, BorderLayout.NORTH);
        playerAPanel.add(dicePanelA, BorderLayout.CENTER);

        JPanel playerBPanel = new JPanel(new BorderLayout());
        JLabel playerBLabel = new JLabel("玩家 B", JLabel.CENTER);
        playerBLabel.setFont(new Font("Microsoft JhengHei", Font.BOLD, 18));
        dicePanelB = new DicePanel();
        playerBPanel.add(playerBLabel, BorderLayout.NORTH);
        playerBPanel.add(dicePanelB, BorderLayout.CENTER);

        diceContainer.add(playerAPanel);
        diceContainer.add(playerBPanel);

        // ===== 中間區域 =====
        JPanel centerPanel = new JPanel(new BorderLayout(5, 10));
        centerPanel.add(namePanel, BorderLayout.NORTH);
        centerPanel.add(diceContainer, BorderLayout.CENTER);

        roundLabel = new JLabel("目前第 0 / 10 回合", JLabel.CENTER);
        roundLabel.setFont(new Font("Microsoft JhengHei", Font.BOLD, 16));

        scoreLabel = new JLabel("玩家 A：0 勝　　玩家 B：0 勝　　平手：0", JLabel.CENTER);
        scoreLabel.setFont(new Font("Microsoft JhengHei", Font.BOLD, 16));

        resultLabel = new JLabel("請輸入玩家名稱，按下「開始新對戰」", JLabel.CENTER);
        resultLabel.setFont(new Font("Microsoft JhengHei", Font.BOLD, 16));

        JPanel statusPanel = new JPanel(new GridLayout(3, 1, 5, 5));
        statusPanel.add(roundLabel);
        statusPanel.add(scoreLabel);
        statusPanel.add(resultLabel);

        centerPanel.add(statusPanel, BorderLayout.SOUTH);
        add(centerPanel, BorderLayout.CENTER);

        // ===== 按鈕 =====
        rollButton = new JButton("擲骰子（下一回合）");
        newMatchButton = new JButton("開始新對戰");

        Font buttonFont = new Font("Microsoft JhengHei", Font.BOLD, 15);
        rollButton.setFont(buttonFont);
        newMatchButton.setFont(buttonFont);

        rollButton.setEnabled(false);

        rollButton.addActionListener(e -> rollRound());
        newMatchButton.addActionListener(e -> startNewMatch());

        JPanel buttonPanel = new JPanel();
        buttonPanel.add(rollButton);
        buttonPanel.add(newMatchButton);

        // ===== 排行榜 =====
        leaderboardLabel = new JLabel("", JLabel.CENTER);
        leaderboardLabel.setFont(new Font("Microsoft JhengHei", Font.BOLD, 14));
        updateLeaderboardDisplay();

        JPanel bottomPanel = new JPanel(new GridLayout(2, 1, 5, 5));
        bottomPanel.add(buttonPanel);
        bottomPanel.add(leaderboardLabel);

        add(bottomPanel, BorderLayout.SOUTH);

        setVisible(true);
    }

    // ===== 開始一場新對戰 =====
    private void startNewMatch() {

        String nameA = playerAField.getText().trim();
        String nameB = playerBField.getText().trim();

        if (nameA.isEmpty() || nameB.isEmpty()) {
            JOptionPane.showMessageDialog(
                    this,
                    "請輸入兩位玩家的名稱！",
                    "提醒",
                    JOptionPane.INFORMATION_MESSAGE
            );
            return;
        }

        if (nameA.equals(nameB)) {
            JOptionPane.showMessageDialog(
                    this,
                    "兩位玩家請使用不同的名稱！",
                    "提醒",
                    JOptionPane.INFORMATION_MESSAGE
            );
            return;
        }

        playerA = nameA;
        playerB = nameB;

        round = 0;
        winsA = 0;
        winsB = 0;
        draws = 0;

        dicePanelA.setNumber(1);
        dicePanelB.setNumber(1);

        roundLabel.setText("目前第 0 / 10 回合");
        scoreLabel.setText(
                playerA + "：0 勝　　" + playerB + "：0 勝　　平手：0"
        );
        resultLabel.setText("對戰開始！按下「擲骰子」進行第一回合。");

        rollButton.setEnabled(true);
    }

    // ===== 進行一回合 =====
    private void rollRound() {

        if (round >= 10) {
            return;
        }

        int diceA = random.nextInt(6) + 1;
        int diceB = random.nextInt(6) + 1;

        dicePanelA.setNumber(diceA);
        dicePanelB.setNumber(diceB);

        round++;

        if (diceA > diceB) {
            winsA++;
            resultLabel.setText(
                    "本回合：" + playerA + " 獲勝！"
                    + "（" + diceA + " 比 " + diceB + "）"
            );
        } else if (diceB > diceA) {
            winsB++;
            resultLabel.setText(
                    "本回合：" + playerB + " 獲勝！"
                    + "（" + diceB + " 比 " + diceA + "）"
            );
        } else {
            draws++;
            resultLabel.setText(
                    "本回合平手！雙方都是 " + diceA + " 點。"
            );
        }

        roundLabel.setText("目前第 " + round + " / 10 回合");
        scoreLabel.setText(
                playerA + "：" + winsA + " 勝　　"
                + playerB + "：" + winsB + " 勝　　"
                + "平手：" + draws
        );

        if (round == 10) {
            finishMatch();
        }
    }

    // ===== 結束比賽並更新歷史勝場 =====
    private void finishMatch() {

        rollButton.setEnabled(false);

        if (winsA > winsB) {
            leaderboard.addWin(playerA);
            resultLabel.setText(
                    "🎉 " + playerA + " 贏得本場比賽！"
            );
        } else if (winsB > winsA) {
            leaderboard.addWin(playerB);
            resultLabel.setText(
                    "🎉 " + playerB + " 贏得本場比賽！"
            );
        } else {
            resultLabel.setText("本場比賽平手！雙方都沒有增加歷史勝場。");
        }

        updateLeaderboardDisplay();

        JOptionPane.showMessageDialog(
                this,
                "本場比賽結束！\n"
                + playerA + "： " + winsA + " 勝\n"
                + playerB + "： " + winsB + " 勝\n"
                + "平手回合：" + draws + "\n\n"
                + "歷史排行榜已更新！",
                "比賽結果",
                JOptionPane.INFORMATION_MESSAGE
        );
    }

    // ===== 顯示歷史排行榜前三名 =====
    private void updateLeaderboardDisplay() {

        List<Map.Entry<String, Integer>> topThree =
                leaderboard.getTopThree();

        StringBuilder text = new StringBuilder(
                "<html><div style='text-align:center;'>"
        );

        text.append("🏆 歷史對戰排行榜（累積獲勝場數）<br>");

        if (topThree.isEmpty()) {
            text.append("目前還沒有比賽紀錄");
        } else {
            for (int i = 0; i < topThree.size(); i++) {
                Map.Entry<String, Integer> entry = topThree.get(i);

                text.append(i + 1)
                    .append(". ")
                    .append(entry.getKey())
                    .append("：")
                    .append(entry.getValue())
                    .append(" 勝<br>");
            }
        }

        text.append("</div></html>");
        leaderboardLabel.setText(text.toString());
    }

    // ===== 主程式 =====
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            new Extension1();
        });
    }
}

// =====================================================
// Factory：負責建立排行榜物件
// =====================================================
class LeaderboardFactory {

    public static Leaderboard createLeaderboard() {
        return new Leaderboard();
    }
}

// =====================================================
// Leaderboard：負責記錄玩家歷史獲勝場數
// =====================================================
class Leaderboard {

    private HashMap<String, Integer> wins =
            new HashMap<String, Integer>();

    // 玩家贏得一場比賽，歷史勝場加一
    public void addWin(String playerName) {

        if (wins.containsKey(playerName)) {
            wins.put(playerName, wins.get(playerName) + 1);
        } else {
            wins.put(playerName, 1);
        }
    }

    // 依照歷史勝場由高到低排序，取得前三名
    public List<Map.Entry<String, Integer>> getTopThree() {

        List<Map.Entry<String, Integer>> ranking =
                new ArrayList<Map.Entry<String, Integer>>(wins.entrySet());

        Collections.sort(
                ranking,
                new Comparator<Map.Entry<String, Integer>>() {
                    @Override
                    public int compare(
                            Map.Entry<String, Integer> a,
                            Map.Entry<String, Integer> b) {
                        return b.getValue().compareTo(a.getValue());
                    }
                }
        );

        if (ranking.size() > 3) {
            return new ArrayList<Map.Entry<String, Integer>>(
                    ranking.subList(0, 3)
            );
        }

        return ranking;
    }
}

// =====================================================
// 自訂骰子面板
// =====================================================
class DicePanel extends JPanel {

    private int number = 1;

    public DicePanel() {
        setBackground(Color.WHITE);
        setPreferredSize(new Dimension(250, 210));
    }

    public void setNumber(int number) {
        this.number = number;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {

        super.paintComponent(g);

        Graphics2D g2 = (Graphics2D) g.create();

        g2.setRenderingHint(
                RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON
        );

        int size = 130;
        int x = (getWidth() - size) / 2;
        int y = (getHeight() - size) / 2;

        // 骰子陰影
        g2.setColor(new Color(180, 180, 180));
        g2.fillRoundRect(x + 6, y + 8, size, size, 30, 30);

        // 骰子本體
        g2.setColor(Color.WHITE);
        g2.fillRoundRect(x, y, size, size, 30, 30);

        // 骰子邊框
        g2.setColor(new Color(150, 150, 150));
        g2.setStroke(new BasicStroke(2));
        g2.drawRoundRect(x, y, size, size, 30, 30);

        int pipSize = 20;

        int left = x + 35;
        int center = x + size / 2 - pipSize / 2;
        int right = x + size - 55;

        int top = y + 30;
        int middle = y + size / 2 - pipSize / 2;
        int bottom = y + size - 50;

        if (number == 1) {
            g2.setColor(Color.RED);
        } else if (number == 6) {
            g2.setColor(Color.GREEN);
        } else {
            g2.setColor(Color.BLACK);
        }

        switch (number) {
            case 1:
                drawPip(g2, center, middle, pipSize);
                break;
            case 2:
                drawPip(g2, left, top, pipSize);
                drawPip(g2, right, bottom, pipSize);
                break;
            case 3:
                drawPip(g2, left, top, pipSize);
                drawPip(g2, center, middle, pipSize);
                drawPip(g2, right, bottom, pipSize);
                break;
            case 4:
                drawPip(g2, left, top, pipSize);
                drawPip(g2, right, top, pipSize);
                drawPip(g2, left, bottom, pipSize);
                drawPip(g2, right, bottom, pipSize);
                break;
            case 5:
                drawPip(g2, left, top, pipSize);
                drawPip(g2, right, top, pipSize);
                drawPip(g2, center, middle, pipSize);
                drawPip(g2, left, bottom, pipSize);
                drawPip(g2, right, bottom, pipSize);
                break;
            case 6:
                drawPip(g2, left, top, pipSize);
                drawPip(g2, right, top, pipSize);
                drawPip(g2, left, middle, pipSize);
                drawPip(g2, right, middle, pipSize);
                drawPip(g2, left, bottom, pipSize);
                drawPip(g2, right, bottom, pipSize);
                break;
        }

        g2.dispose();
    }

    private void drawPip(Graphics2D g2, int x, int y, int size) {
        g2.fillOval(x, y, size, size);
    }
}
