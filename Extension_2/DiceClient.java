import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.*;
import java.net.Socket;

public class DiceClient extends JFrame {
    private static final Color BG_DARK = new Color(15, 23, 42);
    private static final Color CARD_DARK = new Color(30, 41, 59);
    private static final Color P1_COLOR = new Color(56, 189, 248);
    private static final Color P2_COLOR = new Color(251, 113, 133);

    private final String host;
    private final int port;
    private final String playerName;

    private int mySlot = 0;
    private int currentTurnSlot = 1;
    private boolean connected = false;

    private Socket socket;
    private BufferedReader in;
    private PrintWriter out;

    private JLabel lblTurnBanner;
    private JLabel lblScore;
    private JLabel lblP1Title;
    private JLabel lblP2Title;
    private JLabel lblStats;
    private JLabel lblRank;

    private DicePanel[] p1Dice = new DicePanel[2];
    private DicePanel[] p2Dice = new DicePanel[2];
    private JButton btnRoll;

    private JTextArea chatArea;
    private JTextField chatInput;

    private int totalRolls = 0;
    private int[] freq = new int[7];

    static class DicePanel extends JPanel {
        private int value = 1;
        private final Color accentColor;
        private boolean highlightWinner = false;

        DicePanel(Color accentColor) {
            this.accentColor = accentColor;
            setOpaque(false);
            setPreferredSize(new Dimension(112, 112));
        }

        void setValue(int value) {
            this.value = Math.max(1, Math.min(6, value));
            repaint();
        }

        void setHighlightWinner(boolean highlightWinner) {
            this.highlightWinner = highlightWinner;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int pad = 8;
            int size = Math.min(getWidth(), getHeight()) - pad * 2;
            int x = (getWidth() - size) / 2;
            int y = (getHeight() - size) / 2;

            g2.setColor(new Color(0, 0, 0, 75));
            g2.fillRoundRect(x + 4, y + 6, size, size, 24, 24);

            g2.setColor(new Color(248, 250, 252));
            g2.fillRoundRect(x, y, size, size, 24, 24);

            g2.setColor(highlightWinner ? new Color(250, 204, 21) : accentColor);
            g2.setStroke(new BasicStroke(highlightWinner ? 4.5f : 3f));
            g2.drawRoundRect(x, y, size, size, 24, 24);

            int L = x + size / 4, M = x + size / 2, R = x + size * 3 / 4;
            int T = y + size / 4, C = y + size / 2, B = y + size * 3 / 4;
            int[][][] pips = {
                {},
                {{M, C}},
                {{L, T}, {R, B}},
                {{L, T}, {M, C}, {R, B}},
                {{L, T}, {R, T}, {L, B}, {R, B}},
                {{L, T}, {R, T}, {M, C}, {L, B}, {R, B}},
                {{L, T}, {R, T}, {L, C}, {R, C}, {L, B}, {R, B}}
            };

            int rad = Math.max(5, size / 11);
            g2.setColor(value == 1 ? new Color(220, 38, 38) : (value == 6 ? new Color(22, 163, 74) : new Color(15, 23, 42)));
            for (int[] p : pips[value]) {
                g2.fillOval(p[0] - rad, p[1] - rad, rad * 2, rad * 2);
            }
            g2.dispose();
        }
    }

    public DiceClient(String host, int port, String playerName) {
        super("雙人連線骰子對戰 + 聊天室 - " + playerName);
        this.host = host;
        this.port = port;
        this.playerName = playerName;
        initUI();
        connectAsync();
    }

    private static String escape(String text) {
        if (text == null) return "";
        return text.replace("\\", "\\\\").replace("|", "｜").replace("\r", "").replace("\n", " ");
    }

    private void initUI() {
        setSize(1020, 660);
        setMinimumSize(new Dimension(880, 560));
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        setLocationRelativeTo(null);
        getContentPane().setBackground(BG_DARK);
        setLayout(new BorderLayout(12, 12));

        JPanel arenaPanel = new JPanel(new BorderLayout(12, 12));
        arenaPanel.setBackground(CARD_DARK);
        arenaPanel.setBorder(new EmptyBorder(16, 16, 16, 16));

        JPanel headerPanel = new JPanel(new BorderLayout(6, 6));
        headerPanel.setOpaque(false);
        lblTurnBanner = new JLabel("正在連線至伺服器...", JLabel.CENTER);
        lblTurnBanner.setFont(new Font("Microsoft JhengHei", Font.BOLD, 20));
        lblTurnBanner.setForeground(Color.WHITE);

        lblScore = new JLabel("戰績 0 - 0", JLabel.CENTER);
        lblScore.setFont(new Font("Microsoft JhengHei", Font.BOLD, 14));
        lblScore.setForeground(new Color(226, 232, 240));

        headerPanel.add(lblTurnBanner, BorderLayout.CENTER);
        headerPanel.add(lblScore, BorderLayout.SOUTH);
        arenaPanel.add(headerPanel, BorderLayout.NORTH);

        JPanel diceGrid = new JPanel(new GridLayout(2, 1, 14, 14));
        diceGrid.setOpaque(false);
        diceGrid.add(buildPlayerRow("玩家 1", P1_COLOR, p1Dice, true));
        diceGrid.add(buildPlayerRow("玩家 2", P2_COLOR, p2Dice, false));
        arenaPanel.add(diceGrid, BorderLayout.CENTER);

        JPanel bottomArena = new JPanel(new BorderLayout(8, 8));
        bottomArena.setOpaque(false);

        btnRoll = new JButton("擲骰子（等待回合）");
        btnRoll.setFont(new Font("Microsoft JhengHei", Font.BOLD, 16));
        btnRoll.setBackground(new Color(37, 99, 235));
        btnRoll.setForeground(Color.WHITE);
        btnRoll.setFocusPainted(false);
        btnRoll.setEnabled(false);
        btnRoll.addActionListener(e -> sendRoll());

        lblStats = new JLabel("點數統計：1:0 2:0 3:0 4:0 5:0 6:0", JLabel.CENTER);
        lblStats.setFont(new Font("Microsoft JhengHei", Font.PLAIN, 12));
        lblStats.setForeground(new Color(148, 163, 184));

        bottomArena.add(btnRoll, BorderLayout.CENTER);
        bottomArena.add(lblStats, BorderLayout.SOUTH);
        arenaPanel.add(bottomArena, BorderLayout.SOUTH);

        JPanel rightPanel = new JPanel(new BorderLayout(10, 10));
        rightPanel.setBackground(CARD_DARK);
        rightPanel.setBorder(new EmptyBorder(16, 16, 16, 16));

        JPanel rankBox = new JPanel(new BorderLayout(4, 4));
        rankBox.setBackground(new Color(15, 23, 42));
        rankBox.setBorder(new EmptyBorder(10, 12, 10, 12));
        JLabel rankTitle = new JLabel("🏆 勝場排行榜（前三名）");
        rankTitle.setFont(new Font("Microsoft JhengHei", Font.BOLD, 13));
        rankTitle.setForeground(new Color(250, 204, 21));
        lblRank = new JLabel("尚無勝場紀錄");
        lblRank.setFont(new Font("Microsoft JhengHei", Font.PLAIN, 12));
        lblRank.setForeground(new Color(226, 232, 240));
        rankBox.add(rankTitle, BorderLayout.NORTH);
        rankBox.add(lblRank, BorderLayout.CENTER);
        rightPanel.add(rankBox, BorderLayout.NORTH);

        chatArea = new JTextArea();
        chatArea.setEditable(false);
        chatArea.setLineWrap(true);
        chatArea.setWrapStyleWord(true);
        chatArea.setBackground(new Color(15, 23, 42));
        chatArea.setForeground(new Color(241, 245, 249));
        chatArea.setFont(new Font("Microsoft JhengHei", Font.PLAIN, 13));
        JScrollPane chatScroll = new JScrollPane(chatArea);
        chatScroll.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(new Color(51, 65, 85)),
                "對戰聊天室",
                0, 0,
                new Font("Microsoft JhengHei", Font.BOLD, 12),
                new Color(148, 163, 184)
        ));
        rightPanel.add(chatScroll, BorderLayout.CENTER);

        JPanel chatBottom = new JPanel(new BorderLayout(6, 6));
        chatBottom.setOpaque(false);

        JPanel quickBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        quickBar.setOpaque(false);
        for (String phrase : new String[]{"GG!", "運氣不錯", "輪到你囉", "再來一局"}) {
            JButton qBtn = new JButton(phrase);
            qBtn.setFont(new Font("Microsoft JhengHei", Font.PLAIN, 11));
            qBtn.addActionListener(e -> sendChat(phrase));
            quickBar.add(qBtn);
        }

        JPanel inputRow = new JPanel(new BorderLayout(6, 0));
        inputRow.setOpaque(false);
        chatInput = new JTextField();
        chatInput.setFont(new Font("Microsoft JhengHei", Font.PLAIN, 13));
        chatInput.addActionListener(e -> {
            sendChat(chatInput.getText());
            chatInput.setText("");
        });
        JButton btnSend = new JButton("送出");
        btnSend.setFont(new Font("Microsoft JhengHei", Font.BOLD, 12));
        btnSend.addActionListener(e -> {
            sendChat(chatInput.getText());
            chatInput.setText("");
        });
        inputRow.add(chatInput, BorderLayout.CENTER);
        inputRow.add(btnSend, BorderLayout.EAST);

        chatBottom.add(quickBar, BorderLayout.NORTH);
        chatBottom.add(inputRow, BorderLayout.SOUTH);
        rightPanel.add(chatBottom, BorderLayout.SOUTH);

        JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, arenaPanel, rightPanel);
        splitPane.setResizeWeight(0.64);
        splitPane.setDividerSize(6);
        add(splitPane, BorderLayout.CENTER);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                if (out != null) out.println("BYE");
                dispose();
                System.exit(0);
            }
        });
    }

    private JPanel buildPlayerRow(String defaultTitle, Color color, DicePanel[] diceArr, boolean isP1) {
        JPanel row = new JPanel(new BorderLayout(10, 6));
        row.setBackground(new Color(15, 23, 42));
        row.setBorder(new EmptyBorder(12, 14, 12, 14));

        JLabel title = new JLabel(defaultTitle);
        title.setFont(new Font("Microsoft JhengHei", Font.BOLD, 16));
        title.setForeground(color);
        if (isP1) lblP1Title = title; else lblP2Title = title;

        JPanel dicePair = new JPanel(new FlowLayout(FlowLayout.CENTER, 20, 4));
        dicePair.setOpaque(false);
        diceArr[0] = new DicePanel(color);
        diceArr[1] = new DicePanel(color);
        dicePair.add(diceArr[0]);
        dicePair.add(diceArr[1]);

        row.add(title, BorderLayout.WEST);
        row.add(dicePair, BorderLayout.CENTER);
        return row;
    }

    private void connectAsync() {
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                socket = new Socket(host, port);
                in = new BufferedReader(new InputStreamReader(socket.getInputStream(), "UTF-8"));
                out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), "UTF-8"), true);
                connected = true;
                out.println("JOIN|" + escape(playerName));

                String line;
                while ((line = in.readLine()) != null) {
                    final String msg = line;
                    SwingUtilities.invokeLater(() -> handleServerMessage(msg));
                }
                return null;
            }

            @Override
            protected void done() {
                if (!connected) {
                    lblTurnBanner.setText("無法連線至伺服器 (" + host + ":" + port + ")");
                    JOptionPane.showMessageDialog(DiceClient.this, "請先啟動 DiceServer！", "連線失敗", JOptionPane.ERROR_MESSAGE);
                } else {
                    btnRoll.setEnabled(false);
                    appendSystem("已與伺服器中斷連線");
                }
            }
        }.execute();
    }

    private void handleServerMessage(String msg) {
        String[] parts = msg.split("\\|", -1);
        switch (parts[0]) {
            case "SLOT" -> mySlot = Integer.parseInt(parts[1]);
            case "ROOM" -> {
                String n1 = parts[1], n2 = parts[2];
                currentTurnSlot = Integer.parseInt(parts[3]);
                String turnName = parts[4];
                int count = Integer.parseInt(parts[5]);

                lblP1Title.setText("玩家1：" + n1);
                lblP2Title.setText("玩家2：" + n2);

                if (count < 2) {
                    lblTurnBanner.setText("等待另一位玩家加入...");
                    btnRoll.setEnabled(false);
                } else {
                    boolean myTurn = (currentTurnSlot == mySlot);
                    lblTurnBanner.setText(myTurn ? "🎯 輪到你擲骰子了！" : "⏳ 等待 " + turnName + " 擲骰子...");
                    btnRoll.setEnabled(myTurn);
                    btnRoll.setText(myTurn ? "擲骰子（你的回合）" : "等待對手回合");
                }
            }
            case "ROLLED" -> {
                int slot = Integer.parseInt(parts[1]);
                String who = parts[2];
                String[] vals = parts[3].split(",");
                int a = Integer.parseInt(vals[0]);
                int b = Integer.parseInt(vals[1]);
                animatePlayerDice(slot, a, b);
                appendSystem(who + " 擲出 " + a + " + " + b + " = " + (a + b));
            }
            case "ROUND_RESULT" -> {
                String outcome = parts[1];
                String winnerName = parts[2];
                int sum1 = Integer.parseInt(parts[3]);
                int sum2 = Integer.parseInt(parts[4]);
                String score = parts[5];

                clearHighlights();
                if ("P1".equals(outcome)) {
                    p1Dice[0].setHighlightWinner(true);
                    p1Dice[1].setHighlightWinner(true);
                    lblTurnBanner.setText("🏆 " + winnerName + " 獲勝！（" + sum1 + " vs " + sum2 + "）");
                } else if ("P2".equals(outcome)) {
                    p2Dice[0].setHighlightWinner(true);
                    p2Dice[1].setHighlightWinner(true);
                    lblTurnBanner.setText("🏆 " + winnerName + " 獲勝！（" + sum1 + " vs " + sum2 + "）");
                } else {
                    lblTurnBanner.setText("🤝 平手！（" + sum1 + " vs " + sum2 + "）");
                }
                lblScore.setText("戰績 " + score);
                appendSystem("本局結果：" + ("TIE".equals(outcome) ? "平手" : winnerName + " 勝"));
            }
            case "CHAT" -> {
                chatArea.append("[" + parts[1] + "] " + parts[2] + "\n");
                chatArea.setCaretPosition(chatArea.getDocument().getLength());
            }
            case "RANK_DATA" -> lblRank.setText(parts[1]);
            case "SYSTEM" -> appendSystem(parts[1]);
        }
    }

    private void animatePlayerDice(int slot, int a, int b) {
        DicePanel[] target = (slot == 1) ? p1Dice : p2Dice;
        if (slot == 1) clearHighlights();

        btnRoll.setEnabled(false);
        int[] tick = {0};
        Timer timer = new Timer(55, e -> {
            target[0].setValue((int) (Math.random() * 6) + 1);
            target[1].setValue((int) (Math.random() * 6) + 1);
            if (++tick[0] >= 10) {
                ((Timer) e.getSource()).stop();
                target[0].setValue(a);
                target[1].setValue(b);
                recordStats(a, b);
            }
        });
        timer.start();
    }

    private void clearHighlights() {
        for (DicePanel d : p1Dice) d.setHighlightWinner(false);
        for (DicePanel d : p2Dice) d.setHighlightWinner(false);
    }

    private void recordStats(int a, int b) {
        freq[a]++;
        freq[b]++;
        totalRolls += 2;
        lblStats.setText(String.format(
                "累計 %d 顆｜1:%d  2:%d  3:%d  4:%d  5:%d  6:%d",
                totalRolls, freq[1], freq[2], freq[3], freq[4], freq[5], freq[6]
        ));
    }

    private void sendRoll() {
        if (out != null && connected) {
            btnRoll.setEnabled(false);
            out.println("ROLL");
        }
    }

    private void sendChat(String text) {
        String trimmed = (text == null) ? "" : text.trim();
        if (!trimmed.isEmpty() && out != null && connected) {
            out.println("SAY|" + escape(trimmed));
        }
    }

    private void appendSystem(String text) {
        chatArea.append("＊ [系統] " + text + "\n");
        chatArea.setCaretPosition(chatArea.getDocument().getLength());
    }

    public static void main(String[] args) {
        String host = (args.length > 0) ? args[0] : "127.0.0.1";
        int port = (args.length > 1) ? Integer.parseInt(args[1]) : 2525;

        SwingUtilities.invokeLater(() -> {
            String name = JOptionPane.showInputDialog(null, "請輸入玩家暱稱：", "加入雙人對戰", JOptionPane.PLAIN_MESSAGE);
            if (name == null) System.exit(0);
            name = name.trim().isEmpty() ? "玩家" : name.trim();
            new DiceClient(host, port, name).setVisible(true);
        });
    }
}
