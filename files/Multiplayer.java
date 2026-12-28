import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class Multiplayer {
    public static final int PORTA_PC = 25565;
    public static final int PORTA_WEB = 25566;
    public boolean ativo = false;
    public boolean ehHost = false;
    public String ipServidor = "";

    private ServerSocket serverSocketPC;
    private ServerSocket serverSocketWeb;
    private Socket clientSocket;
    private DataOutputStream outCliente;
    private final List<DataOutputStream> clientesPC = Collections.synchronizedList(new ArrayList<>());
    private final List<OutputStream> clientesWeb = Collections.synchronizedList(new ArrayList<>());

    public final ConcurrentHashMap<Integer, Steve> jogadoresRemotos = new ConcurrentHashMap<>();
    private final int meuId = new Random().nextInt(900000) + 100000;

    public interface CallbackRede {
        void aoReceberSeed(long seed);
        void aoReceberBloco(int x, int y, int z, byte id);
    }

    private CallbackRede callback;
    public void setCallback(CallbackRede cb) { this.callback = cb; }

    public String iniciarHost(long seedMundo) {
        try {
            serverSocketPC = new ServerSocket(PORTA_PC);
            serverSocketWeb = new ServerSocket(PORTA_WEB);
            ehHost = true;
            ativo = true;
            ipServidor = InetAddress.getLocalHost().getHostAddress();

            new Thread(() -> {
                while (ativo && !serverSocketPC.isClosed()) {
                    try {
                        Socket s = serverSocketPC.accept();
                        DataOutputStream out = new DataOutputStream(new BufferedOutputStream(s.getOutputStream()));
                        DataInputStream in = new DataInputStream(new BufferedInputStream(s.getInputStream()));
                        out.writeByte(1);
                        out.writeLong(seedMundo);
                        out.flush();
                        clientesPC.add(out);
                        escutarPC(in, out);
                    } catch (Exception ignored) {}
                }
            }).start();

            new Thread(() -> {
                while (ativo && !serverSocketWeb.isClosed()) {
                    try {
                        Socket s = serverSocketWeb.accept();
                        aceitarWebSocket(s, seedMundo);
                    } catch (Exception ignored) {}
                }
            }).start();

            return ipServidor;
        } catch (Exception e) {
            return "Erro: " + e.getMessage();
        }
    }
    private void aceitarWebSocket(Socket s, long seedMundo) {
        new Thread(() -> {
            int idWeb = -1;
            OutputStream out = null;
            try {
                InputStream in = s.getInputStream();
                out = s.getOutputStream();
                BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
                String line, key = null;
                while ((line = reader.readLine()) != null && !line.isEmpty()) {
                    if (line.startsWith("Sec-WebSocket-Key:")) key = line.substring(18).trim();
                }
                if (key == null) return;

                String accept = Base64.getEncoder().encodeToString(
                    MessageDigest.getInstance("SHA-1").digest((key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").getBytes(StandardCharsets.UTF_8))
                );
                String handshake = "HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: " + accept + "\r\n\r\n";
                out.write(handshake.getBytes(StandardCharsets.UTF_8));
                out.flush();

                clientesWeb.add(out);
                enviarTextoWeb(out, "SEED:" + seedMundo);

                while (ativo) {
                    int b1 = in.read();
                    if (b1 == -1) break;
                    int b2 = in.read();
                    int len = b2 & 127;
                    if (len == 126) len = ((in.read() & 255) << 8) | (in.read() & 255);
                    byte[] mask = new byte[4];
                    in.readNBytes(mask, 0, 4);
                    byte[] payload = new byte[len];
                    in.readNBytes(payload, 0, len);
                    for (int i = 0; i < len; i++) payload[i] ^= mask[i % 4];

                    String msg = new String(payload, StandardCharsets.UTF_8);
                    String[] p = msg.split(":");
                    if (p[0].equals("POS") && p.length >= 7) {
                        idWeb = Integer.parseInt(p[1]);
                        double x = Double.parseDouble(p[2]), y = Double.parseDouble(p[3]), z = Double.parseDouble(p[4]);
                        double yaw = Double.parseDouble(p[5]), cam = Double.parseDouble(p[6]);
                        Steve st = jogadoresRemotos.computeIfAbsent(idWeb, k -> new Steve());
                        st.x = x; st.y = y; st.z = z; st.yaw = yaw; st.tempoCaminhada = cam;
                        retransmitirPosicao(idWeb, x, y, z, yaw, cam, null, out);
                    } else if (p[0].equals("BLK") && p.length >= 5) {
                        int bx = Integer.parseInt(p[1]), by = Integer.parseInt(p[2]), bz = Integer.parseInt(p[3]);
                        byte idB = Byte.parseByte(p[4]);
                        if (callback != null) callback.aoReceberBloco(bx, by, bz, idB);
                        retransmitirBloco(bx, by, bz, idB, null, out);
                    }
                }
            } catch (Exception ignored) {
                if (idWeb != -1) jogadoresRemotos.remove(idWeb);
                if (out != null) clientesWeb.remove(out);
            }
        }).start();
    }
    private void enviarTextoWeb(OutputStream out, String texto) {
        try {
            byte[] raw = texto.getBytes(StandardCharsets.UTF_8);
            synchronized (out) {
                out.write(0x81);
                if (raw.length <= 125) out.write(raw.length);
                else { out.write(126); out.write((raw.length >> 8) & 255); out.write(raw.length & 255); }
                out.write(raw);
                out.flush();
            }
        } catch (Exception ignored) {}
    }

    public boolean conectarCliente(String ip) {
        try {
            clientSocket = new Socket();
            clientSocket.connect(new InetSocketAddress(ip, PORTA_PC), 4000);
            outCliente = new DataOutputStream(new BufferedOutputStream(clientSocket.getOutputStream()));
            DataInputStream in = new DataInputStream(new BufferedInputStream(clientSocket.getInputStream()));
            ehHost = false; ativo = true; ipServidor = ip;
            escutarPC(in, null);
            return true;
        } catch (Exception e) { return false; }
    }

    private void escutarPC(DataInputStream in, DataOutputStream origemHost) {
        new Thread(() -> {
            int idRemoto = -1;
            try {
                while (ativo) {
                    byte tipo = in.readByte();
                    if (tipo == 1) {
                        long seed = in.readLong();
                        if (callback != null) callback.aoReceberSeed(seed);
                    } else if (tipo == 2) {
                        idRemoto = in.readInt();
                        double x = in.readDouble(), y = in.readDouble(), z = in.readDouble();
                        double yaw = in.readDouble(), cam = in.readDouble();
                        Steve s = jogadoresRemotos.computeIfAbsent(idRemoto, k -> new Steve());
                        s.x = x; s.y = y; s.z = z; s.yaw = yaw; s.tempoCaminhada = cam;
                        if (ehHost) retransmitirPosicao(idRemoto, x, y, z, yaw, cam, origemHost, null);
                    } else if (tipo == 3) {
                        int bx = in.readInt(), by = in.readInt(), bz = in.readInt();
                        byte idBloco = in.readByte();
                        if (callback != null) callback.aoReceberBloco(bx, by, bz, idBloco);
                        if (ehHost) retransmitirBloco(bx, by, bz, idBloco, origemHost, null);
                    }
                }
            } catch (Exception ignored) {
                if (idRemoto != -1) jogadoresRemotos.remove(idRemoto);
                if (origemHost != null) clientesPC.remove(origemHost);
            }
        }).start();
    }

    public void enviarMinhaPosicao(Steve s) {
        if (!ativo) return;
        if (ehHost) retransmitirPosicao(meuId, s.x, s.y, s.z, s.yaw, s.tempoCaminhada, null, null);
        else if (outCliente != null) {
            try {
                synchronized (outCliente) {
                    outCliente.writeByte(2); outCliente.writeInt(meuId);
                    outCliente.writeDouble(s.x); outCliente.writeDouble(s.y); outCliente.writeDouble(s.z);
                    outCliente.writeDouble(s.yaw); outCliente.writeDouble(s.tempoCaminhada); outCliente.flush();
                }
            } catch (Exception ignored) {}
        }
    }

    public void enviarBloco(int x, int y, int z, byte idBloco) {
        if (!ativo) return;
        if (ehHost) retransmitirBloco(x, y, z, idBloco, null, null);
        else if (outCliente != null) {
            try {
                synchronized (outCliente) {
                    outCliente.writeByte(3); outCliente.writeInt(x); outCliente.writeInt(y); outCliente.writeInt(z);
                    outCliente.writeByte(idBloco); outCliente.flush();
                }
            } catch (Exception ignored) {}
        }
    }

    private void retransmitirPosicao(int id, double x, double y, double z, double yaw, double cam, DataOutputStream ignPC, OutputStream ignWeb) {
        synchronized (clientesPC) {
            for (DataOutputStream out : clientesPC) {
                if (out == ignPC) continue;
                try { synchronized (out) { out.writeByte(2); out.writeInt(id); out.writeDouble(x); out.writeDouble(y); out.writeDouble(z); out.writeDouble(yaw); out.writeDouble(cam); out.flush(); } } catch (Exception ignored) {}
            }
        }
        String msgWeb = "POS:" + id + ":" + x + ":" + y + ":" + z + ":" + yaw + ":" + cam;
        synchronized (clientesWeb) { for (OutputStream out : clientesWeb) if (out != ignWeb) enviarTextoWeb(out, msgWeb); }
    }

    private void retransmitirBloco(int x, int y, int z, byte idBloco, DataOutputStream ignPC, OutputStream ignWeb) {
        synchronized (clientesPC) {
            for (DataOutputStream out : clientesPC) {
                if (out == ignPC) continue;
                try { synchronized (out) { out.writeByte(3); out.writeInt(x); out.writeInt(y); out.writeInt(z); out.writeByte(idBloco); out.flush(); } } catch (Exception ignored) {}
            }
        }
        String msgWeb = "BLK:" + x + ":" + y + ":" + z + ":" + idBloco;
        synchronized (clientesWeb) { for (OutputStream out : clientesWeb) if (out != ignWeb) enviarTextoWeb(out, msgWeb); }
    }

    public void encerrar() {
        ativo = false; jogadoresRemotos.clear(); clientesPC.clear(); clientesWeb.clear();
        try { if (serverSocketPC != null) serverSocketPC.close(); } catch (Exception ignored) {}
        try { if (serverSocketWeb != null) serverSocketWeb.close(); } catch (Exception ignored) {}
        try { if (clientSocket != null) clientSocket.close(); } catch (Exception ignored) {}
    }
}
