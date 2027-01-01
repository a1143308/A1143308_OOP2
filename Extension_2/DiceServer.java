import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;

public class DiceServer {
    public static final int DEFAULT_PORT = 2525;

    static class PlayerSession {
        final int slot;
        final Socket socket;
        final BufferedReader in;
        final PrintWriter out;
        String name;
        int wins = 0;

        Integer d1 = null;
        Integer d2 = null;

        PlayerSession(int slot, Socket socket) throws IOException {
            this.slot = slot;
            this.socket = socket;
            this.name = "玩家" + slot;
            this.in = new BufferedReader(new InputStreamReader(socket.getInputStream(), "UTF-8"));
            this.out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), "UTF-8"), true);
        }

        int total() {
            return (d1 == null ? 0 : d1) + (d2 == null ? 0 : d2);
        }

        void resetDice() {
            d1 = null;
            d2 = null;
        }

        void send(String msg) {
            out.println(msg);
        }
    }

    private static final List<PlayerSession> sessions = new CopyOnWriteArrayList<>();
    private static final Map<String, Integer> rankWins = new HashMap<>();
    private static final Object LOCK = new Object();
    private static int currentTurnSlot = 1;

    private static String escape(String text) {
        if (text == null) return "";
        return text.replace("\\", "\\\\").replace("|", "｜").replace("\r", "").replace("\n", " ");
    }

    public static void main(String[] args) throws IOException {
        int port = (args.length > 0) ? Integer.parseInt(args[0]) : DEFAULT_PORT;
        ServerSocket serverSocket = new ServerSocket(port);
        System.out.println("骰子雙人對戰伺服器啟動 (port=" + port + ")");

        while (true) {
            Socket socket = serverSocket.accept();
            synchronized (LOCK) {
                if (sessions.size() >= 2) {
                    PrintWriter tmp = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), "UTF-8"), true);
                    tmp.println("SYSTEM|房間已滿（目前僅支援兩人連線對戰）");
                    socket.close();
                    continue;
                }
                int slot = sessions.stream().noneMatch(s -> s.slot == 1) ? 1 : 2;
                PlayerSession session = new PlayerSession(slot, socket);
                sessions.add(session);
                System.out.println("玩家 Slot " + slot + " 連線: " + socket.getInetAddress());
                new Thread(() -> serve(session)).start();
            }
        }
    }

    private static void serve(PlayerSession session) {
        try {
            session.send("SLOT|" + session.slot);
            session.send("RANK_DATA|" + escape(formatTopThree()));

            String line;
            while ((line = session.in.readLine()) != null) {
                if (line.startsWith("JOIN|")) {
                    String n = line.substring(5).trim();
                    if (!n.isEmpty()) session.name = escape(n);
                    broadcast("SYSTEM|" + session.name + " 加入對戰房！");
                    broadcastRoom();
                    broadcast("RANK_DATA|" + escape(formatTopThree()));
                } else if (line.startsWith("SAY|")) {
                    String msg = line.substring(4).trim();
                    if (!msg.isEmpty()) {
                        broadcast("CHAT|" + escape(session.name) + "|" + escape(msg));
                    }
                } else if (line.equals("RANK")) {
                    session.send("RANK_DATA|" + escape(formatTopThree()));
                } else if (line.equals("ROLL")) {
                    handleRoll(session);
                } else if (line.equals("BYE")) {
                    break;
                }
            }
        } catch (IOException e) {
            System.out.println("玩家斷線 (" + session.name + "): " + e.getMessage());
        } finally {
            removeSession(session);
        }
    }

    private static void handleRoll(PlayerSession session) {
        synchronized (LOCK) {
            PlayerSession p1 = findSlot(1);
            PlayerSession p2 = findSlot(2);
            if (p1 == null || p2 == null) {
                session.send("SYSTEM|等待另一位玩家加入後才能擲骰");
                return;
            }
            if (session.slot != currentTurnSlot) {
                session.send("SYSTEM|還沒輪到你的回合！");
                return;
            }

            Random rnd = new Random();
            int a = rnd.nextInt(6) + 1;
            int b = rnd.nextInt(6) + 1;
            session.d1 = a;
            session.d2 = b;

            broadcast("ROLLED|" + session.slot + "|" + escape(session.name) + "|" + a + "," + b);

            if (session.slot == 1) {
                currentTurnSlot = 2;
                broadcastRoom();
            } else {
                int sum1 = p1.total();
                int sum2 = p2.total();
                String outcome;
                String winnerName = "TIE";

                if (sum1 > sum2) {
                    outcome = "P1";
                    winnerName = p1.name;
                    p1.wins++;
                    recordRankWin(p1.name);
                } else if (sum2 > sum1) {
                    outcome = "P2";
                    winnerName = p2.name;
                    p2.wins++;
                    recordRankWin(p2.name);
                } else {
                    outcome = "TIE";
                }

                broadcast("ROUND_RESULT|" + outcome + "|" + escape(winnerName) + "|" + sum1 + "|" + sum2 + "|" + p1.wins + "-" + p2.wins);
                broadcast("RANK_DATA|" + escape(formatTopThree()));

                p1.resetDice();
                p2.resetDice();
                currentTurnSlot = 1;
                broadcastRoom();
            }
        }
    }

    private static synchronized void recordRankWin(String name) {
        rankWins.put(name, rankWins.getOrDefault(name, 0) + 1);
    }

    private static synchronized String formatTopThree() {
        if (rankWins.isEmpty()) return "尚無勝場紀錄";
        List<Map.Entry<String, Integer>> entries = new ArrayList<>(rankWins.entrySet());
        entries.sort(new Comparator<Map.Entry<String, Integer>>() {
            @Override
            public int compare(Map.Entry<String, Integer> a, Map.Entry<String, Integer> b) {
                return Integer.compare(b.getValue(), a.getValue());
            }
        });
        int limit = Math.min(3, entries.size());
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < limit; i++) {
            if (i > 0) sb.append(" / ");
            Map.Entry<String, Integer> e = entries.get(i);
            sb.append("#").append(i + 1).append(" ").append(e.getKey()).append("(").append(e.getValue()).append("勝)");
        }
        return sb.toString();
    }

    private static PlayerSession findSlot(int slot) {
        for (PlayerSession s : sessions) {
            if (s.slot == slot) return s;
        }
        return null;
    }

    private static void broadcastRoom() {
        PlayerSession p1 = findSlot(1);
        PlayerSession p2 = findSlot(2);
        String n1 = (p1 != null) ? p1.name : "等待中...";
        String n2 = (p2 != null) ? p2.name : "等待中...";
        String turnName = (currentTurnSlot == 1) ? n1 : n2;
        broadcast("ROOM|" + n1 + "|" + n2 + "|" + currentTurnSlot + "|" + turnName + "|" + sessions.size());
    }

    private static void broadcast(String msg) {
        for (PlayerSession s : sessions) {
            try {
                s.send(msg);
            } catch (Exception ex) {
                removeSession(s);
            }
        }
    }

    private static void removeSession(PlayerSession session) {
        synchronized (LOCK) {
            if (sessions.remove(session)) {
                try { session.socket.close(); } catch (IOException ignored) {}
                System.out.println("玩家離開: " + session.name);
                broadcast("SYSTEM|" + session.name + " 已離開房間");
                for (PlayerSession s : sessions) s.resetDice();
                currentTurnSlot = 1;
                broadcastRoom();
            }
        }
    }
}
