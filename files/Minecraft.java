import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;

public class Minecraft extends JPanel implements Runnable {
    final int LARGURA = 320;
    final int ALTURA = 200;
    final int ESCALA = 3;

    final int LARGURA_TELA = Toolkit.getDefaultToolkit().getScreenSize().width;
    final int ALTURA_TELA = Toolkit.getDefaultToolkit().getScreenSize().height;

    int estadoJogo = 0;
    String mundoAtualNome = "Mundo 1";
    long inicioCarregamento = 0;
    int progressoCarregamento = 0;

    BufferedImage tela;
    int[] pixels;

    final int ALTURA_MUNDO = MundoInfinito.ALTURA;
    int renderDistance = 52;
    long seedAtual = System.currentTimeMillis();
    MundoInfinito mundo;
    volatile boolean mundoPronto = false;

    int[][] texturas = new int[24][256];
    List<int[]> tochas = new ArrayList<>();
    List<Mob> mobs = new ArrayList<>();
    List<double[]> flechas = new ArrayList<>();
    List<TntAtiva> tntsAtivas = new ArrayList<>();
    Random rand = new Random();

    Steve steve = new Steve();
    Multiplayer rede = new Multiplayer();
    int timerRede = 0;

    double pitch = 0.0;
    boolean terceiraPessoa = true;
    int slotAtual = 0;
    byte[] hotbar = {18, 21, 23, 1, 3, 4, 15, 16, 19};
    int[] qtdItens = new int[24];
    boolean modoCriativo = false;

    String[] nomesBlocos = {
        "Ar", "Grama", "Terra", "Pedra", "Madeira", "Folhas", "Agua", "Flor",
        "Areia", "Vidro", "Cacto", "Carvao", "Ouro", "Diamante", "Bedrock",
        "Tabuas", "Tocha", "Tijolos", "Picareta Diamante", "TNT", "Maca",
        "Espada Diamante", "Neve", "Arco e Flecha"
    };

    boolean[] teclas = new boolean[256];
    boolean botaoDireitoSegurado = false;
    int cooldownBloco = 0;
    int fpsAtual = 0;
    double tempoDia = 0.25;
    double distPassos = 0;
    int timerFome = 0;
    int timerSpawn = 0;

    Clima clima = new Clima(LARGURA_TELA, ALTURA_TELA);
    int intervaloAutoSaveSeg = 30;
    int timerAutoSave = 0;
    int animacaoAutoSave = 0;

    boolean pausado = false;
    boolean inventarioAberto = false;
    JPanel painelInicio;
    JPanel painelMundos;
    DefaultListModel<String> modeloListaMundos;
    JList<String> listaVisualMundos;
    JPanel painelPause;
    JPanel painelConfig;
    JPanel painelInventario;
    JButton[] botoesInv = new JButton[24];

    Robot robot;
    boolean mouseTravado = false;
    boolean ignoraProximoMovimentoMouse = false;
    double sensibilidadeMouse = 0.0035;
    Cursor cursorInvisivel;

    public Minecraft() {
        setPreferredSize(new Dimension(LARGURA_TELA, ALTURA_TELA));
        setLayout(null);
        setFocusable(true);

        tela = new BufferedImage(LARGURA, ALTURA, BufferedImage.TYPE_INT_RGB);
        pixels = ((DataBufferInt) tela.getRaster().getDataBuffer()).getData();

        try {
            robot = new Robot();
            BufferedImage imgCursor = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
            cursorInvisivel = Toolkit.getDefaultToolkit().createCustomCursor(imgCursor, new Point(0, 0), "invisivel");
        } catch (Exception ignored) {}

        iniciarItensIniciais();
        gerarTexturas();
        criarMenuInicial();
        criarMenuMundos();
        criarMenusPause();
        criarMenuInventario();

        rede.setCallback(new Multiplayer.CallbackRede() {
            public void aoReceberSeed(long seed) {
                recriarMundo(seed);
                mundoPronto = true;
            }
            public void aoReceberBloco(int x, int y, int z, byte id) {
                if (mundo != null) mundo.setBloco(x, y, z, id);
            }
        });

        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_E, 0), "toggleInv");
        getActionMap().put("toggleInv", new AbstractAction() {
            public void actionPerformed(ActionEvent e) {
                if (estadoJogo == 3 && !pausado) alternarInventario();
            }
        });
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "toggleEsc");
        getActionMap().put("toggleEsc", new AbstractAction() {
            public void actionPerformed(ActionEvent e) {
                if (estadoJogo != 3) return;
                if (inventarioAberto) alternarInventario();
                else alternarPause();
            }
        });

        Som.iniciarPlaylist();

        addKeyListener(new KeyAdapter() {
            public void keyPressed(KeyEvent e) {
                if (estadoJogo != 3 || pausado || inventarioAberto) return;
                int k = e.getKeyCode();
                if (k < 256) teclas[k] = true;
                if (k == KeyEvent.VK_F5) terceiraPessoa = !terceiraPessoa;
                if (k >= KeyEvent.VK_1 && k <= KeyEvent.VK_9) {
                    slotAtual = k - KeyEvent.VK_1;
                }
            }
            public void keyReleased(KeyEvent e) {
                if (e.getKeyCode() < 256) teclas[e.getKeyCode()] = false;
            }
        });

        addMouseWheelListener(e -> {
            if (estadoJogo != 3 || pausado || inventarioAberto) return;
            slotAtual = (slotAtual + e.getWheelRotation()) % 9;
            if (slotAtual < 0) slotAtual += 9;
        });

        addMouseListener(new MouseAdapter() {
            public void mousePressed(MouseEvent e) {
                if (estadoJogo != 3 || pausado || inventarioAberto) return;
                requestFocus();
                if (!mouseTravado) {
                    travarMouse(true);
                } else {
                    if (SwingUtilities.isRightMouseButton(e)) {
                        botaoDireitoSegurado = true;
                        cooldownBloco = 10;
                        interagir(true);
                    } else {
                        interagir(false);
                    }
                }
            }
            public void mouseReleased(MouseEvent e) {
                if (SwingUtilities.isRightMouseButton(e)) {
                    botaoDireitoSegurado = false;
                }
            }
        });

        addMouseMotionListener(new MouseMotionAdapter() {
            public void mouseMoved(MouseEvent e) { processarMovimentoMouse(e); }
            public void mouseDragged(MouseEvent e) { processarMovimentoMouse(e); }
        });
    }
    private void iniciarItensIniciais() {
        for (int i = 0; i < qtdItens.length; i++) qtdItens[i] = 0;
        qtdItens[18] = 1;
        qtdItens[21] = 1;
        qtdItens[23] = 1;
        qtdItens[16] = 8;
        qtdItens[20] = 3;
    }

    private void criarMenuInicial() {
        int larguraTela = LARGURA_TELA;
        int alturaTela = ALTURA_TELA;
        int cx = larguraTela / 2 - 150;

        painelInicio = new JPanel(null);
        painelInicio.setBounds(0, 0, larguraTela, alturaTela);
        painelInicio.setBackground(new Color(45, 32, 22));

        JLabel logo = new JLabel("MINECRAFT 2", SwingConstants.CENTER);
        logo.setForeground(new Color(120, 220, 80));
        logo.setFont(new Font("Consolas", Font.BOLD, 52));
        logo.setBounds(larguraTela / 2 - 250, 100, 500, 60);
        painelInicio.add(logo);

        JLabel sub = new JLabel("Java Edition - Mundo Infinito, LAN Multiplayer & Survival", SwingConstants.CENTER);
        sub.setForeground(Color.LIGHT_GRAY);
        sub.setFont(new Font("Consolas", Font.BOLD, 15));
        sub.setBounds(larguraTela / 2 - 270, 155, 540, 25);
        painelInicio.add(sub);

        JButton btnJogar = criarBotaoMinecraft("Um Jogador (Mundos)", cx, 230);
        btnJogar.addActionListener(e -> {
            atualizarListaMundos();
            painelInicio.setVisible(false);
            painelMundos.setVisible(true);
            estadoJogo = 1;
        });
        painelInicio.add(btnJogar);

        JButton btnMulti = criarBotaoMinecraft("Multiplayer (Entrar IP)", cx, 290);
        btnMulti.setBackground(new Color(65, 115, 160));
        btnMulti.addActionListener(e -> {
            String ip = JOptionPane.showInputDialog(this, "Digite o IP do amigo (ou 127.0.0.1 para testar no mesmo PC):", "127.0.0.1");
            if (ip != null && !ip.trim().isEmpty()) {
                mundoAtualNome = "LAN_" + ip.trim();
                painelInicio.setVisible(false);
                progressoCarregamento = 0;
                inicioCarregamento = System.currentTimeMillis();
                mundoPronto = false;
                estadoJogo = 2;
                new Thread(() -> {
                    if (!rede.conectarCliente(ip.trim())) {
                        SwingUtilities.invokeLater(() -> {
                            JOptionPane.showMessageDialog(this, "Não foi possível conectar em " + ip, "Erro de Conexão", JOptionPane.ERROR_MESSAGE);
                            estadoJogo = 0;
                            painelInicio.setVisible(true);
                        });
                    }
                }).start();
            }
        });
        painelInicio.add(btnMulti);

        JButton btnSair = criarBotaoMinecraft("Sair do Jogo", cx, 350);
        btnSair.addActionListener(e -> System.exit(0));
        painelInicio.add(btnSair);

        add(painelInicio);
    }

    private void criarMenuMundos() {
        int larguraTela = LARGURA_TELA;
        int alturaTela = ALTURA_TELA;
        int cx = larguraTela / 2 - 220;

        painelMundos = new JPanel(null);
        painelMundos.setBounds(0, 0, larguraTela, alturaTela);
        painelMundos.setBackground(new Color(35, 25, 18));
        painelMundos.setVisible(false);

        JLabel tit = new JLabel("SELECIONAR MUNDO (saved_worlds)", SwingConstants.CENTER);
        tit.setForeground(Color.WHITE);
        tit.setFont(new Font("Consolas", Font.BOLD, 24));
        tit.setBounds(cx, 55, 440, 35);
        painelMundos.add(tit);

        modeloListaMundos = new DefaultListModel<>();
        listaVisualMundos = new JList<>(modeloListaMundos);
        listaVisualMundos.setBackground(new Color(20, 20, 20));
        listaVisualMundos.setForeground(Color.WHITE);
        listaVisualMundos.setSelectionBackground(new Color(86, 152, 47));
        listaVisualMundos.setFont(new Font("Consolas", Font.BOLD, 18));

        JScrollPane scroll = new JScrollPane(listaVisualMundos);
        scroll.setBounds(cx, 105, 440, 240);
        scroll.setBorder(BorderFactory.createLineBorder(Color.GRAY, 2));
        painelMundos.add(scroll);

        JButton btnEntrar = criarBotaoMinecraft("Entrar no Mundo", cx, 365);
        btnEntrar.setBounds(cx, 365, 290, 44);
        btnEntrar.addActionListener(e -> {
            String sel = listaVisualMundos.getSelectedValue();
            if (sel != null) iniciarCarregamentoMundo(sel, false);
        });
        painelMundos.add(btnEntrar);

        JButton btnNovo = criarBotaoMinecraft("+", cx + 300, 365);
        btnNovo.setBounds(cx + 300, 365, 65, 44);
        btnNovo.setFont(new Font("Consolas", Font.BOLD, 24));
        btnNovo.setBackground(new Color(65, 130, 45));
        btnNovo.addActionListener(e -> {
            String nome = JOptionPane.showInputDialog(this, "Nome do novo mundo:", "Mundo " + (modeloListaMundos.size() + 1));
            if (nome != null && !nome.trim().isEmpty()) {
                nome = nome.trim().replaceAll("[^a-zA-Z0-9 _-]", "");
                if (!nome.isEmpty()) iniciarCarregamentoMundo(nome, true);
            }
        });
        painelMundos.add(btnNovo);

        JButton btnDeletar = criarBotaoMinecraft("\uD83D\uDDD1", cx + 375, 365);
        btnDeletar.setBounds(cx + 375, 365, 65, 44);
        btnDeletar.setFont(new Font("Segoe UI Emoji", Font.PLAIN, 20));
        btnDeletar.setBackground(new Color(160, 50, 50));
        btnDeletar.addActionListener(e -> {
            String sel = listaVisualMundos.getSelectedValue();
            if (sel != null) {
                int op = JOptionPane.showConfirmDialog(this, "Deletar '" + sel + "' para sempre?", "Excluir Mundo", JOptionPane.YES_NO_OPTION);
                if (op == JOptionPane.YES_OPTION) {
                    SaveMundo.deletarMundo(sel);
                    atualizarListaMundos();
                }
            }
        });
        painelMundos.add(btnDeletar);

        JButton btnVoltarInicio = criarBotaoMinecraft("Voltar ao Menu Inicial", cx, 425);
        btnVoltarInicio.setBounds(cx, 425, 440, 40);
        btnVoltarInicio.addActionListener(e -> {
            painelMundos.setVisible(false);
            painelInicio.setVisible(true);
            estadoJogo = 0;
        });
        painelMundos.add(btnVoltarInicio);

        add(painelMundos);
    }

    private void atualizarListaMundos() {
        modeloListaMundos.clear();
        for (String m : SaveMundo.listarMundos()) {
            modeloListaMundos.addElement(m);
        }
        if (!modeloListaMundos.isEmpty()) listaVisualMundos.setSelectedIndex(0);
    }
    private void iniciarCarregamentoMundo(String nomeMundo, boolean criarNovo) {
        mundoAtualNome = nomeMundo;
        painelMundos.setVisible(false);
        progressoCarregamento = 0;
        inicioCarregamento = System.currentTimeMillis();
        mundoPronto = false;
        estadoJogo = 2;

        new Thread(() -> {
            if (criarNovo) {
                recriarMundo(System.currentTimeMillis());
                SaveMundo.salvar(mundoAtualNome, this);
                mundoPronto = true;
            } else {
                if (!SaveMundo.carregar(mundoAtualNome, this)) {
                    SwingUtilities.invokeLater(() -> {
                        JOptionPane.showMessageDialog(this, "Erro: O arquivo '" + nomeMundo + ".mine2' está corrompido ou incompatível!", "Save Inválido", JOptionPane.ERROR_MESSAGE);
                        estadoJogo = 1;
                        painelMundos.setVisible(true);
                    });
                    return;
                }
                mundo.reconstruirCacheRender(steve.x, steve.z, true);
                mobs.clear();
                flechas.clear();
                tntsAtivas.clear();
                spawnarMobs(0, 12);
                mundoPronto = true;
            }
        }).start();
    }

    private void travarMouse(boolean travar) {
        mouseTravado = travar;
        if (travar && cursorInvisivel != null) {
            setCursor(cursorInvisivel);
            centralizarMouse();
        } else {
            setCursor(Cursor.getDefaultCursor());
        }
    }

    private void centralizarMouse() {
        if (robot == null || !isShowing()) return;
        Point loc = getLocationOnScreen();
        ignoraProximoMovimentoMouse = true;
        robot.mouseMove(loc.x + getWidth() / 2, loc.y + getHeight() / 2);
    }

    private void processarMovimentoMouse(MouseEvent e) {
        if (estadoJogo != 3 || !mouseTravado || pausado || inventarioAberto) return;
        if (ignoraProximoMovimentoMouse) {
            ignoraProximoMovimentoMouse = false;
            return;
        }
        int dx = e.getX() - getWidth() / 2;
        int dy = e.getY() - getHeight() / 2;
        if (dx != 0 || dy != 0) {
            steve.yaw += dx * sensibilidadeMouse;
            pitch = Math.max(-1.56, Math.min(1.56, pitch - dy * sensibilidadeMouse));
            centralizarMouse();
        }
    }

    private boolean ehNoite() {
        double onda = Math.sin(tempoDia * Math.PI * 2.0);
        return onda < 0.0;
    }

    private void recriarMundo(long novaSeed) {
        seedAtual = novaSeed;
        tochas.clear();
        mobs.clear();
        flechas.clear();
        tntsAtivas.clear();
        iniciarItensIniciais();
        mundo = new MundoInfinito(seedAtual);
        mundo.reconstruirCacheRender(0, 0, true);
        steve.nascerNoChao(mundo);
        steve.vida = 20;
        steve.fome = 20;
        spawnarMobs(0, 12);
    }

    private void spawnarMobs(int tipo, int qtd) {
        for (int i = 0; i < qtd; i++) {
            double ang = rand.nextDouble() * Math.PI * 2;
            double dist = 10 + rand.nextDouble() * 24;
            int mx = (int) Math.floor(steve.x + Math.cos(ang) * dist);
            int mz = (int) Math.floor(steve.z + Math.sin(ang) * dist);

            for (int my = 2; my < ALTURA_MUNDO - 2; my++) {
                byte b = mundo.getBloco(mx, my, mz);
                if (b == 1 || b == 8 || b == 22) {
                    int nivelCreeper = 1;
                    if (tipo == 2) {
                        int r = rand.nextInt(100);
                        if (r < 15) nivelCreeper = 3;
                        else if (r < 45) nivelCreeper = 2;
                    }
                    mobs.add(new Mob(mx + 0.5, my - 1.2, mz + 0.5, tipo, nivelCreeper));
                    break;
                }
            }
        }
    }

    private void voltarParaSuperficie() {
        int bx = (int) Math.floor(steve.x);
        int bz = (int) Math.floor(steve.z);
        mundo.reconstruirCacheRender(steve.x, steve.z, true);
        steve.velY = 0;

        for (int by = 2; by < ALTURA_MUNDO - 1; by++) {
            byte b = mundo.getBloco(bx, by, bz);
            if (b != 0 && b != 6 && b != 7 && b != 16) {
                if (by - 1 >= 0) mundo.setBloco(bx, by - 1, bz, (byte) 0);
                if (by - 2 >= 0) mundo.setBloco(bx, by - 2, bz, (byte) 0);
                steve.x = bx + 0.5;
                steve.z = bz + 0.5;
                steve.y = by - 1.5;
                steve.noChao = true;
                return;
            }
        }
        steve.y = 40.0;
    }
    private void alternarPause() {
        pausado = !pausado;
        botaoDireitoSegurado = false;
        for (int i = 0; i < 256; i++) teclas[i] = false;
        painelConfig.setVisible(false);
        painelPause.setVisible(pausado);
        travarMouse(!pausado);
        if (!pausado) requestFocusInWindow();
        repaint();
    }

    private void alternarInventario() {
        inventarioAberto = !inventarioAberto;
        botaoDireitoSegurado = false;
        for (int i = 0; i < 256; i++) teclas[i] = false;
        if (inventarioAberto) atualizarTextosInventario();
        painelInventario.setVisible(inventarioAberto);
        travarMouse(!inventarioAberto);
        if (!inventarioAberto) requestFocusInWindow();
        repaint();
    }

    private void atualizarTextosInventario() {
        byte[] todosItens = {1, 2, 3, 4, 5, 7, 8, 9, 10, 11, 12, 13, 15, 16, 17, 18, 19, 20, 21, 22, 23};
        for (byte id : todosItens) {
            if (botoesInv[id] != null) {
                String q = modoCriativo ? "INF" : String.valueOf(qtdItens[id]);
                botoesInv[id].setText(nomesBlocos[id] + " [" + q + "]");
            }
        }
    }

    private void criarMenuInventario() {
        int larguraTela = LARGURA_TELA;
        int alturaTela = ALTURA_TELA;
        painelInventario = new JPanel(null);
        painelInventario.setBounds(0, 0, larguraTela, alturaTela);
        painelInventario.setBackground(new Color(0, 0, 0, 185));
        painelInventario.setVisible(false);

        JLabel tit = new JLabel("MOCHILA & CRAFTING [E] - Clique para equipar", SwingConstants.CENTER);
        tit.setForeground(Color.WHITE);
        tit.setFont(new Font("Consolas", Font.BOLD, 18));
        tit.setBounds(larguraTela / 2 - 330, 25, 530, 28);
        painelInventario.add(tit);

        JButton btnFechar = new JButton("[X] Fechar");
        btnFechar.setBounds(larguraTela / 2 + 210, 22, 115, 32);
        btnFechar.setBackground(new Color(180, 45, 45));
        btnFechar.setForeground(Color.WHITE);
        btnFechar.setFont(new Font("Consolas", Font.BOLD, 12));
        btnFechar.setFocusable(false);
        btnFechar.addActionListener(e -> alternarInventario());
        painelInventario.add(btnFechar);

        byte[] todosItens = {1, 2, 3, 4, 5, 7, 8, 9, 10, 11, 12, 13, 15, 16, 17, 18, 19, 20, 21, 22, 23};
        int cols = 5;
        int startX = larguraTela / 2 - 325;
        int startY = 65;

        for (int i = 0; i < todosItens.length; i++) {
            final byte id = todosItens[i];
            int bx = startX + (i % cols) * 132;
            int by = startY + (i / cols) * 44;
            JButton btn = new JButton(nomesBlocos[id]);
            btn.setBounds(bx, by, 126, 38);
            btn.setBackground(new Color(texturas[id][8 + 8 * 16]));
            btn.setForeground(Color.WHITE);
            btn.setFont(new Font("Consolas", Font.BOLD, 10));
            btn.setBorder(BorderFactory.createLineBorder(Color.BLACK, 2));
            btn.setFocusable(false);
            btn.addActionListener(e -> {
                hotbar[slotAtual] = id;
                alternarInventario();
            });
            botoesInv[id] = btn;
            painelInventario.add(btn);
        }
        JLabel titCraft = new JLabel("RECEITAS DE CRAFTING (Clique para fabricar)", SwingConstants.CENTER);
        titCraft.setForeground(new Color(255, 215, 0));
        titCraft.setFont(new Font("Consolas", Font.BOLD, 16));
        titCraft.setBounds(larguraTela / 2 - 325, 295, 650, 25);
        painelInventario.add(titCraft);

        adicionarBotaoCraft("4x Tabuas (1 Madeira)", startX, 325, () -> craftar(4, 1, 15, 4));
        adicionarBotaoCraft("4x Tochas (1 Tabua + 1 Carvao)", startX + 220, 325, () -> craftar2(15, 1, 11, 1, 16, 4));
        adicionarBotaoCraft("1x Vidro (1 Areia)", startX + 440, 325, () -> craftar(8, 1, 9, 1));

        adicionarBotaoCraft("1x TNT (2 Areia + 2 Carvao)", startX, 373, () -> craftar2(8, 2, 11, 2, 19, 1));
        adicionarBotaoCraft("1x Picareta Diam. (2 Tabua + 3 Diam.)", startX + 220, 373, () -> craftar2(15, 2, 13, 3, 18, 1));
        adicionarBotaoCraft("1x Espada Diam. (1 Tabua + 2 Diam.)", startX + 440, 373, () -> craftar2(15, 1, 13, 2, 21, 1));

        adicionarBotaoCraft("1x Arco e Flecha (3 Tabuas)", startX, 421, () -> craftar(15, 3, 23, 1));
        adicionarBotaoCraft("2x Tijolos (2 Pedras)", startX + 220, 421, () -> craftar(3, 2, 17, 2));

        JButton btnModo = new JButton("Alternar Modo: SOBREVIVENCIA");
        btnModo.setBounds(startX + 440, 421, 210, 40);
        btnModo.setBackground(new Color(70, 90, 140));
        btnModo.setForeground(Color.WHITE);
        btnModo.setFont(new Font("Consolas", Font.BOLD, 11));
        btnModo.setFocusable(false);
        btnModo.addActionListener(e -> {
            modoCriativo = !modoCriativo;
            btnModo.setText(modoCriativo ? "Alternar Modo: CRIATIVO" : "Alternar Modo: SOBREVIVENCIA");
            atualizarTextosInventario();
        });
        painelInventario.add(btnModo);

        add(painelInventario);
    }

    private void adicionarBotaoCraft(String texto, int x, int y, Runnable acao) {
        JButton b = new JButton(texto);
        b.setBounds(x, y, 210, 40);
        b.setBackground(new Color(90, 65, 40));
        b.setForeground(Color.WHITE);
        b.setFont(new Font("Consolas", Font.BOLD, 10));
        b.setBorder(BorderFactory.createLineBorder(Color.BLACK, 2));
        b.setFocusable(false);
        b.addActionListener(e -> acao.run());
        painelInventario.add(b);
    }

    private void craftar(int mat1, int q1, int resultado, int qRes) {
        if (qtdItens[mat1] >= q1) {
            qtdItens[mat1] -= q1;
            qtdItens[resultado] += qRes;
            hotbar[slotAtual] = (byte) resultado;
            Som.tocarEfeitoBloco(true);
            atualizarTextosInventario();
        } else {
            Som.tocarDano();
        }
    }

    private void craftar2(int mat1, int q1, int mat2, int q2, int resultado, int qRes) {
        if (qtdItens[mat1] >= q1 && qtdItens[mat2] >= q2) {
            qtdItens[mat1] -= q1;
            qtdItens[mat2] -= q2;
            qtdItens[resultado] += qRes;
            hotbar[slotAtual] = (byte) resultado;
            Som.tocarEfeitoBloco(true);
            atualizarTextosInventario();
        } else {
            Som.tocarDano();
        }
    }
    private void criarMenusPause() {
        int larguraTela = LARGURA_TELA;
        int alturaTela = ALTURA_TELA;
        int cx = larguraTela / 2 - 150;

        painelPause = new JPanel(null);
        painelPause.setBounds(0, 0, larguraTela, alturaTela);
        painelPause.setBackground(new Color(0, 0, 0, 160));
        painelPause.setVisible(false);

        JLabel titulo = new JLabel("JOGO PAUSADO", SwingConstants.CENTER);
        titulo.setForeground(Color.WHITE);
        titulo.setFont(new Font("Consolas", Font.BOLD, 28));
        titulo.setBounds(cx, 45, 300, 40);
        painelPause.add(titulo);

        JButton btnVoltar = criarBotaoMinecraft("Voltar ao Jogo", cx, 100);
        btnVoltar.addActionListener(e -> alternarPause());
        painelPause.add(btnVoltar);

        JButton btnSuperficie = criarBotaoMinecraft("Voltar à Superfície", cx, 152);
        btnSuperficie.addActionListener(e -> {
            voltarParaSuperficie();
            alternarPause();
        });
        painelPause.add(btnSuperficie);

        JButton btnLan = criarBotaoMinecraft("Abrir para LAN (Host)", cx, 204);
        btnLan.setBackground(new Color(65, 115, 160));
        btnLan.addActionListener(e -> {
            if (!rede.ativo) {
                String ip = rede.iniciarHost(seedAtual);
                JOptionPane.showMessageDialog(this, "Mundo aberto para LAN!\nPasse este IP para seus amigos:\n" + ip + "\n(Ou use 127.0.0.1 na 2ª janela do seu PC)");
            } else {
                JOptionPane.showMessageDialog(this, "Servidor ativo no IP: " + rede.ipServidor);
            }
            alternarPause();
        });
        painelPause.add(btnLan);

        JButton btnSpawnCreepers = criarBotaoMinecraft("Invocar Creepers (Nv 1-3)", cx, 256);
        btnSpawnCreepers.addActionListener(e -> {
            mobs.add(new Mob(steve.x + 4, steve.y - 1, steve.z + 4, 2, 1));
            mobs.add(new Mob(steve.x - 4, steve.y - 1, steve.z + 4, 2, 2));
            mobs.add(new Mob(steve.x, steve.y - 1, steve.z + 6, 2, 3));
            alternarPause();
        });
        painelPause.add(btnSpawnCreepers);

        JButton btnConfig = criarBotaoMinecraft("Configurações...", cx, 308);
        btnConfig.addActionListener(e -> {
            painelPause.setVisible(false);
            painelConfig.setVisible(true);
        });
        painelPause.add(btnConfig);

        JButton btnSairMenu = criarBotaoMinecraft("Salvar e Sair ao Menu", cx, 360);
        btnSairMenu.addActionListener(e -> {
            if (!rede.ativo || rede.ehHost) SaveMundo.salvar(mundoAtualNome, this);
            rede.encerrar();
            pausado = false;
            inventarioAberto = false;
            painelPause.setVisible(false);
            painelConfig.setVisible(false);
            travarMouse(false);
            painelInicio.setVisible(true);
            estadoJogo = 0;
            repaint();
        });
        painelPause.add(btnSairMenu);

        painelConfig = new JPanel(null);
        painelConfig.setBounds(0, 0, larguraTela, alturaTela);
        painelConfig.setBackground(new Color(0, 0, 0, 180));
        painelConfig.setVisible(false);

        JLabel titConfig = new JLabel("CONFIGURAÇÕES", SwingConstants.CENTER);
        titConfig.setForeground(Color.WHITE);
        titConfig.setFont(new Font("Consolas", Font.BOLD, 26));
        titConfig.setBounds(cx, 50, 300, 40);
        painelConfig.add(titConfig);

        JLabel lblVol = new JLabel("Volume Geral: 70%", SwingConstants.CENTER);
        lblVol.setForeground(Color.WHITE);
        lblVol.setFont(new Font("Consolas", Font.BOLD, 16));
        lblVol.setBounds(cx, 110, 300, 25);
        painelConfig.add(lblVol);

        JSlider sliderVol = new JSlider(0, 100, 70);
        sliderVol.setBounds(cx, 135, 300, 30);
        sliderVol.setOpaque(false);
        sliderVol.setFocusable(false);
        sliderVol.addChangeListener(e -> {
            int val = sliderVol.getValue();
            lblVol.setText("Volume Geral: " + val + "%");
            Som.setVolume(val / 100.0f);
        });
        painelConfig.add(sliderVol);

        JLabel lblRender = new JLabel("Render Distance: " + renderDistance + " blocos", SwingConstants.CENTER);
        lblRender.setForeground(Color.WHITE);
        lblRender.setFont(new Font("Consolas", Font.BOLD, 16));
        lblRender.setBounds(cx, 185, 300, 25);
        painelConfig.add(lblRender);

        JSlider sliderRender = new JSlider(16, 160, renderDistance);
        sliderRender.setBounds(cx, 210, 300, 30);
        sliderRender.setOpaque(false);
        sliderRender.setFocusable(false);
        sliderRender.addChangeListener(e -> {
            renderDistance = sliderRender.getValue();
            lblRender.setText("Render Distance: " + renderDistance + " blocos");
        });
        painelConfig.add(sliderRender);

        JButton btnAutoSave = criarBotaoMinecraft("Auto-Save: 30s", cx, 260);
        btnAutoSave.addActionListener(e -> {
            if (intervaloAutoSaveSeg == 30) intervaloAutoSaveSeg = 60;
            else if (intervaloAutoSaveSeg == 60) intervaloAutoSaveSeg = 120;
            else if (intervaloAutoSaveSeg == 120) intervaloAutoSaveSeg = 0;
            else intervaloAutoSaveSeg = 30;
            btnAutoSave.setText(intervaloAutoSaveSeg == 0 ? "Auto-Save: DESLIGADO" : "Auto-Save: " + intervaloAutoSaveSeg + "s");
            timerAutoSave = 0;
        });
        painelConfig.add(btnAutoSave);

        JButton btnAplicar = criarBotaoMinecraft("Voltar", cx, 320);
        btnAplicar.addActionListener(e -> {
            painelConfig.setVisible(false);
            painelPause.setVisible(true);
        });
        painelConfig.add(btnAplicar);

        add(painelPause);
        add(painelConfig);
    }

    private JButton criarBotaoMinecraft(String texto, int x, int y) {
        JButton btn = new JButton(texto);
        btn.setBounds(x, y, 300, 42);
        btn.setBackground(new Color(110, 110, 110));
        btn.setForeground(Color.WHITE);
        btn.setFont(new Font("Consolas", Font.BOLD, 17));
        btn.setFocusPainted(false);
        btn.setFocusable(false);
        btn.setBorder(BorderFactory.createLineBorder(Color.BLACK, 2));
        return btn;
    }
    private void gerarTexturas() {
        Random rTex = new Random(42);
        for (int i = 0; i < 256; i++) {
            int r = rTex.nextInt(28) - 14;
            int x = i & 15, y = i >> 4;
            boolean borda = (x == 0 || x == 15 || y == 0 || y == 15);
            int sombraBorda = borda ? -12 : 0;

            int tufoGrama = ((x * 7 + y * 13) % 5 == 0) ? 14 : 0;
            texturas[1][i] = cor(78 + r + tufoGrama + sombraBorda, 158 + r + tufoGrama + sombraBorda, 44 + r + sombraBorda);

            int pedrinha = ((x * 11 + y * 5) % 9 == 0) ? -22 : 0;
            texturas[2][i] = cor(134 + r + pedrinha + sombraBorda, 96 + r + pedrinha + sombraBorda, 67 + r + pedrinha + sombraBorda);

            int veioPedra = ((x + y * 2) % 7 == 0) ? -18 : 0;
            texturas[3][i] = cor(125 + r + veioPedra + sombraBorda, 125 + r + veioPedra + sombraBorda, 128 + r + veioPedra + sombraBorda);

            int casca = (x % 3 == 0) ? -18 : ((x % 2 == 0) ? 10 : 0);
            texturas[4][i] = cor(104 + casca + sombraBorda, 72 + r / 2 + casca + sombraBorda, 40 + casca / 2);

            texturas[5][i] = ((x + y) % 3 == 0) ? cor(28, 84, 18) : cor(56 + r, 138 + r, 40 + r);

            int ondaAgua = ((x + y * 2) % 6 == 0) ? 25 : 0;
            texturas[6][i] = cor(35 + ondaAgua, 115 + r + ondaAgua, 230 + r);

            if (x >= 6 && x <= 9 && y >= 4 && y <= 8) texturas[7][i] = (x == 7 && y == 6) ? 0xFFD700 : 0xFF2A2A;
            else if (x >= 7 && x <= 8 && y > 8) texturas[7][i] = 0x228B22;
            else texturas[7][i] = 0x87CEEB;

            texturas[8][i] = cor(228 + r / 2 + sombraBorda, 212 + r / 2 + sombraBorda, 156 + r / 2 + sombraBorda);

            if (borda || (x + y == 5) || (x + y == 6 && x < 6)) texturas[9][i] = 0xFFFFFF;
            else texturas[9][i] = 0x87CEEB;

            texturas[10][i] = (x % 4 == 0) ? cor(20, 92, 20) : cor(46 + r, 150 + r, 46 + r);

            boolean pintaMin = (x > 2 && x < 13 && y > 2 && y < 13 && (x + y * 3) % 5 == 0);
            texturas[11][i] = pintaMin ? 0x1A1A1A : texturas[3][i];
            texturas[12][i] = pintaMin ? 0xFFE033 : texturas[3][i];
            texturas[13][i] = pintaMin ? 0x55F2FF : texturas[3][i];

            texturas[14][i] = cor(32 + r, 32 + r, 34 + r);

            boolean divTabua = (y % 4 == 0) || (x == 0 && (y / 4) % 2 == 0) || (x == 8 && (y / 4) % 2 == 1);
            texturas[15][i] = divTabua ? cor(125, 88, 45) : cor(188 + r / 2, 148 + r / 2, 86 + r / 2);

            if (x >= 7 && x <= 8 && y >= 3 && y <= 5) texturas[16][i] = 0xFFDD22;
            else if (x >= 7 && x <= 8 && y > 5 && y <= 14) texturas[16][i] = 0x8B5A2B;
            else texturas[16][i] = 0x87CEEB;

            boolean argamassa = (y % 4 == 0) || ((x + (y / 4) * 4) % 8 == 0);
            texturas[17][i] = argamassa ? 0xD4D4D4 : cor(168 + r, 62 + r, 52 + r);

            texturas[18][i] = 0x4EE2EC;
            if (y >= 6 && y <= 9) texturas[19][i] = (x % 2 == 0) ? 0xFFFFFF : 0x111111;
            else texturas[19][i] = (x % 3 == 0) ? 0xB22222 : 0xDC143C;
            texturas[20][i] = 0xE62E2D;
            texturas[21][i] = 0x3CE0D0;
            texturas[22][i] = cor(238 + r / 3, 248 + r / 3, 255);
            texturas[23][i] = 0xA0682A;
        }
    }

    private int cor(int r, int g, int b) {
        r = Math.max(0, Math.min(255, r));
        g = Math.max(0, Math.min(255, g));
        b = Math.max(0, Math.min(255, b));
        return (r << 16) | (g << 8) | b;
    }

    private void explodirTNT(int cx, int cy, int cz) {
        Som.tocarExplosao();
        int raio = 3;
        for (int dx = -raio; dx <= raio; dx++) {
            for (int dy = -raio; dy <= raio; dy++) {
                for (int dz = -raio; dz <= raio; dz++) {
                    if (dx * dx + dy * dy + dz * dz <= raio * raio) {
                        int bx = cx + dx, by = cy + dy, bz = cz + dz;
                        if (by >= 0 && by < ALTURA_MUNDO - 1) {
                            byte alvo = mundo.getBloco(bx, by, bz);
                            if (alvo != 14) {
                                if (alvo == 16) {
                                    final int fx = bx, fy = by, fz = bz;
                                    tochas.removeIf(t -> t[0] == fx && t[1] == fy && t[2] == fz);
                                }
                                mundo.setBloco(bx, by, bz, (byte) 0);
                                rede.enviarBloco(bx, by, bz, (byte) 0);
                            }
                        }
                    }
                }
            }
        }
    }
    private void interagir(boolean botaoDireito) {
        byte itemMao = hotbar[slotAtual];
        boolean temItem = modoCriativo || qtdItens[itemMao] > 0;

        if (botaoDireito && itemMao == 23 && temItem) {
            double[] dir = getDirecaoRaio(0, 0);
            flechas.add(new double[]{steve.x, steve.y - 0.5, steve.z, dir[0] * 0.75, dir[1] * 0.75, dir[2] * 0.75, 180});
            Som.tocarEfeitoBloco(true);
            return;
        }

        if (botaoDireito && itemMao == 20 && temItem && steve.fome < 20) {
            if (!modoCriativo) qtdItens[20]--;
            steve.fome = Math.min(20, steve.fome + 6);
            steve.vida = Math.min(20, steve.vida + 4);
            Som.tocarComer();
            return;
        }

        double[] cam = getPosicaoCamera();
        double[] dir = getDirecaoRaio(0, 0);

        if (!botaoDireito) {
            int dano = (itemMao == 21 && temItem) ? 8 : ((itemMao == 18 && temItem) ? 5 : 2);
            for (double t = 0.5; t <= 5.0; t += 0.2) {
                double rx = cam[0] + dir[0] * t, ry = cam[1] + dir[1] * t, rz = cam[2] + dir[2] * t;
                int bx = (int) Math.floor(rx), by = (int) Math.floor(ry), bz = (int) Math.floor(rz);
                if (by >= 0 && by < ALTURA_MUNDO) {
                    byte b = mundo.getBloco(bx, by, bz);
                    if (b != 0 && b != 6 && b != 7 && b != 16) break;
                }
                for (int i = mobs.size() - 1; i >= 0; i--) {
                    Mob m = mobs.get(i);
                    if (m.checarColisao(rx, ry, rz) != 0) {
                        m.vida -= dano;
                        m.danoTimer = 15;
                        m.velY = -0.15;
                        Som.tocarDano();
                        if (m.vida <= 0) {
                            if (m.tipo == 0) {
                                steve.fome = Math.min(20, steve.fome + 4);
                                qtdItens[20]++;
                            } else if (m.tipo == 2) {
                                qtdItens[19] += m.nivel;
                            }
                            mobs.remove(i);
                        }
                        return;
                    }
                }
            }
        }

        boolean ferramenta = (itemMao == 18 || itemMao == 20 || itemMao == 21 || itemMao == 23);
        int alcance = (itemMao == 18 && temItem) ? 160 : 100;

        if (botaoDireito && !ferramenta && temItem && pitch < -0.65) {
            int sx = (int) Math.floor(steve.x);
            int sz = (int) Math.floor(steve.z);
            int syChao = (int) Math.floor(steve.y + 0.92);

            if (syChao < ALTURA_MUNDO && mundo.getBloco(sx, syChao, sz) != 0) {
                int syNovo = syChao - 1;
                if (syNovo <= 1) {
                    steve.avisoLimiteAltura = 120;
                    return;
                }
                if (mundo.getBloco(sx, syNovo, sz) == 0) {
                    mundo.setBloco(sx, syNovo, sz, itemMao);
                    rede.enviarBloco(sx, syNovo, sz, itemMao);
                    if (!modoCriativo) qtdItens[itemMao]--;
                    if (itemMao == 16) tochas.add(new int[]{sx, syNovo, sz});
                    steve.y = syNovo - 0.92;
                    steve.velY = 0;
                    steve.noChao = true;
                    Som.tocarEfeitoBloco(true);
                    return;
                }
            }
        }

        double rx = cam[0], ry = cam[1], rz = cam[2];
        int ax = (int) Math.floor(rx), ay = (int) Math.floor(ry), az = (int) Math.floor(rz);

        for (int i = 0; i < alcance; i++) {
            rx += dir[0] * 0.08;
            ry += dir[1] * 0.08;
            rz += dir[2] * 0.08;
            int bx = (int) Math.floor(rx), by = (int) Math.floor(ry), bz = (int) Math.floor(rz);
            if (by < 0 || by >= ALTURA_MUNDO) break;

            byte b = mundo.getBloco(bx, by, bz);
            if (b != 0 && b != 6) {
                if (botaoDireito && b == 19) {
                    mundo.setBloco(bx, by, bz, (byte) 0);
                    rede.enviarBloco(bx, by, bz, (byte) 0);
                    tntsAtivas.add(new TntAtiva(bx + 0.5, by + 0.5, bz + 0.5, rand, 0.05));
                } else if (botaoDireito && !ferramenta && temItem) {
                    if (ay <= 1) {
                        steve.avisoLimiteAltura = 120;
                    } else if (ay < ALTURA_MUNDO) {
                        mundo.setBloco(ax, ay, az, itemMao);
                        rede.enviarBloco(ax, ay, az, itemMao);
                        if (!modoCriativo) qtdItens[itemMao]--;
                        if (itemMao == 16) tochas.add(new int[]{ax, ay, az});
                        Som.tocarEfeitoBloco(true);
                    }
                } else if (!botaoDireito && b != 14) {
                    if (b == 16) {
                        final int fx = bx, fy = by, fz = bz;
                        tochas.removeIf(t -> t[0] == fx && t[1] == fy && t[2] == fz);
                    }
                    if (!modoCriativo) {
                        if (b == 5 && rand.nextInt(5) == 0) qtdItens[20]++;
                        else qtdItens[b]++;
                    }
                    mundo.setBloco(bx, by, bz, (byte) 0);
                    rede.enviarBloco(bx, by, bz, (byte) 0);
                    Som.tocarEfeitoBloco(false);
                }
                break;
            }
            ax = bx; ay = by; az = bz;
        }
    }
    private void atualizar() {
        if (pausado || inventarioAberto) return;

        mundo.reconstruirCacheRender(steve.x, steve.z, false);
        clima.atualizar(getWidth(), getHeight());

        if (++timerRede >= 3) {
            timerRede = 0;
            rede.enviarMinhaPosicao(steve);
        }

        if (animacaoAutoSave > 0) animacaoAutoSave--;
        if (intervaloAutoSaveSeg > 0 && (!rede.ativo || rede.ehHost)) {
            timerAutoSave++;
            if (timerAutoSave >= intervaloAutoSaveSeg * 60) {
                timerAutoSave = 0;
                animacaoAutoSave = 120;
                new Thread(() -> SaveMundo.salvar(mundoAtualNome, this)).start();
            }
        }

        if (cooldownBloco > 0) cooldownBloco--;
        if (botaoDireitoSegurado && cooldownBloco == 0) {
            cooldownBloco = 9;
            interagir(true);
        }

        tempoDia = (tempoDia + 0.00014) % 1.0;

        boolean noite = ehNoite();
        if (!noite) {
            mobs.removeIf(m -> m.tipo == 1);
        } else {
            timerSpawn++;
            if (timerSpawn > 180) {
                timerSpawn = 0;
                long zumbis = mobs.stream().filter(m -> m.tipo == 1).count();
                long creepers = mobs.stream().filter(m -> m.tipo == 2).count();
                if (zumbis < 6) spawnarMobs(1, 2);
                if (creepers < 5) spawnarMobs(2, 1);
            }
        }

        for (int i = flechas.size() - 1; i >= 0; i--) {
            double[] f = flechas.get(i);
            f[6]--;
            if (f[6] <= 0) { flechas.remove(i); continue; }
            int bx = (int) Math.floor(f[0]), by = (int) Math.floor(f[1]), bz = (int) Math.floor(f[2]);
            if (by >= 0 && by < ALTURA_MUNDO) {
                byte b = mundo.getBloco(bx, by, bz);
                if (b == 0 || b == 6 || b == 7 || b == 16) {
                    f[0] += f[3]; f[1] += f[4]; f[2] += f[5];
                    f[4] += 0.012;
                }
            }
            for (int mIdx = mobs.size() - 1; mIdx >= 0; mIdx--) {
                Mob m = mobs.get(mIdx);
                if (m.checarColisao(f[0], f[1], f[2]) != 0) {
                    m.vida -= 6;
                    m.danoTimer = 15;
                    Som.tocarDano();
                    if (m.vida <= 0) {
                        if (m.tipo == 0) { steve.fome = Math.min(20, steve.fome + 4); qtdItens[20]++; }
                        else if (m.tipo == 2) qtdItens[19] += m.nivel;
                        mobs.remove(mIdx);
                    }
                    flechas.remove(i);
                    break;
                }
            }
        }

        for (int i = mobs.size() - 1; i >= 0; i--) {
            Mob m = mobs.get(i);
            if (Math.hypot(m.x - steve.x, m.z - steve.z) > 96.0) {
                mobs.remove(i);
                continue;
            }
            boolean ativouCreeper = m.atualizar(steve, mundo, rand);
            if (ativouCreeper) {
                int qtdTnts = (m.nivel == 3) ? 10 : (m.nivel == 2 ? 5 : 1);
                double espalhamento = (m.nivel == 3) ? 0.30 : (m.nivel == 2 ? 0.18 : 0.04);
                for (int t = 0; t < qtdTnts; t++) {
                    tntsAtivas.add(new TntAtiva(m.x, m.y, m.z, rand, espalhamento));
                }
                Som.tocarEfeitoBloco(true);
                mobs.remove(i);
                continue;
            }
            if (m.tipo == 1) {
                double d = Math.hypot(m.x - steve.x, m.z - steve.z);
                if (d < 0.9 && Math.abs(m.y - steve.y) < 1.2) {
                    steve.levarDano(3);
                }
            }
        }

        for (int i = tntsAtivas.size() - 1; i >= 0; i--) {
            TntAtiva tnt = tntsAtivas.get(i);
            if (tnt.atualizar(mundo)) {
                explodirTNT((int) Math.floor(tnt.x), (int) Math.floor(tnt.y), (int) Math.floor(tnt.z));
                double distS = Math.sqrt(Math.pow(tnt.x - steve.x, 2) + Math.pow(tnt.y - steve.y, 2) + Math.pow(tnt.z - steve.z, 2));
                if (distS < 4.5 && !modoCriativo) {
                    steve.levarDano(Math.max(1, (int)(11 - distS * 2)));
                }
                tntsAtivas.remove(i);
            }
        }

        boolean correndo = teclas[KeyEvent.VK_SHIFT] && steve.fome > 4;
        double vel = correndo ? 0.13 : 0.08;
        double rot = 0.04;
        double moveX = 0, moveZ = 0;

        if (teclas[KeyEvent.VK_LEFT]) steve.yaw -= rot;
        if (teclas[KeyEvent.VK_RIGHT]) steve.yaw += rot;
        if (teclas[KeyEvent.VK_UP]) pitch = Math.min(1.56, pitch + rot);
        if (teclas[KeyEvent.VK_DOWN]) pitch = Math.max(-1.56, pitch - rot);

        double sin = Math.sin(steve.yaw), cos = Math.cos(steve.yaw);
        if (teclas[KeyEvent.VK_W]) { moveX += sin * vel; moveZ += cos * vel; }
        if (teclas[KeyEvent.VK_S]) { moveX -= sin * vel; moveZ -= cos * vel; }
        if (teclas[KeyEvent.VK_A]) { moveX -= cos * vel; moveZ += sin * vel; }
        if (teclas[KeyEvent.VK_D]) { moveX += cos * vel; moveZ -= sin * vel; }

        boolean pular = teclas[KeyEvent.VK_SPACE];
        steve.aplicarFisica(moveX, moveZ, pular, mundo);

        if (steve.vida <= 0) {
            steve.vida = 20;
            steve.fome = 20;
            steve.nascerNoChao(mundo);
        }

        boolean andando = (moveX != 0 || moveZ != 0);
        if (andando) {
            steve.tempoCaminhada += correndo ? 0.32 : 0.22;
            distPassos += vel;
            timerFome += correndo ? 3 : 1;
            if (steve.noChao && distPassos > 1.8) {
                distPassos = 0;
                Som.tocarPasso();
            }
        } else {
            steve.tempoCaminhada = 0;
        }

        if (!modoCriativo && timerFome > 900) {
            timerFome = 0;
            if (steve.fome > 0) steve.fome--;
            else steve.levarDano(1);
        }
        if (steve.fome >= 18 && steve.vida < 20 && rand.nextInt(120) == 0) {
            steve.vida++;
        }
    }

    private double[] getPosicaoCamera() {
        if (!terceiraPessoa) return new double[]{steve.x, steve.y - 0.6, steve.z};
        double[] f = getDirecaoRaio(0, 0);
        return new double[]{steve.x - f[0] * 3.5, (steve.y - 0.5) - f[1] * 3.5, steve.z - f[2] * 3.5};
    }

    private double[] getDirecaoRaio(double u, double v) {
        double cosP = Math.cos(pitch), sinP = Math.sin(pitch);
        double ry = v * cosP - sinP;
        double rz = v * sinP + cosP;
        double cosY = Math.cos(steve.yaw), sinY = Math.sin(steve.yaw);
        return new double[]{u * cosY + rz * sinY, ry, -u * sinY + rz * cosY};
    }
    private void renderizar() {
        final double[] cam = getPosicaoCamera();
        final double camX = cam[0], camY = cam[1], camZ = cam[2];
        final double cosP = Math.cos(pitch), sinP = Math.sin(pitch);
        final double cosY = Math.cos(steve.yaw), sinY = Math.sin(steve.yaw);
        final double cosNeg = Math.cos(-steve.yaw), sinNeg = Math.sin(-steve.yaw);
        final int maxPassos = renderDistance + 4;
        final double invRenderDist = 1.0 / renderDistance;
        final double invAltura = 1.0 / ALTURA;
        final double meiaAltura = ALTURA * 0.5;
        final double meiaLargura = LARGURA * 0.5;

        final double ondaDia = Math.sin(tempoDia * Math.PI * 2.0);
        final double luzDia = Math.max(0.14, Math.min(1.0, (ondaDia + 0.35) * 0.85));

        final boolean segurandoTocha = (hotbar[slotAtual] == 16 && (modoCriativo || qtdItens[16] > 0));
        final double steveX = steve.x, steveY = steve.y, steveZ = steve.z;

        final List<int[]> listaTochas = new ArrayList<>();
        for (int[] t : this.tochas) {
            if (Math.abs(t[0] - camX) < 16 && Math.abs(t[2] - camZ) < 16) listaTochas.add(t);
        }

        final List<Mob> listaMobs = new ArrayList<>(this.mobs);
        final List<Steve> listaAmigos = new ArrayList<>(rede.jogadoresRemotos.values());
        final List<double[]> listaFlechas = new ArrayList<>(this.flechas);
        final List<TntAtiva> listaTnts = new ArrayList<>(this.tntsAtivas);

        final double solAng = tempoDia * Math.PI * 2.0;
        final double solX = Math.cos(solAng), solY = -Math.sin(solAng), solZ = 0.25;

        final int baseMapX = (int) Math.floor(camX);
        final int baseMapY = (int) Math.floor(camY);
        final int baseMapZ = (int) Math.floor(camZ);
        final MundoInfinito mundoLocal = this.mundo;
        final byte[][][] blocosCache = mundoLocal.cacheBlocos;
        final int origX = mundoLocal.cacheOrigemX;
        final int origZ = mundoLocal.cacheOrigemZ;
        final int[][] texturasLocal = this.texturas;
        final int altLocal = this.ALTURA_MUNDO;
        final int renderDistLocal = this.renderDistance;
        final boolean isTerceiraPessoa = this.terceiraPessoa;

        IntStream.range(0, ALTURA).parallel().forEach(py -> {
            double v = (py - meiaAltura) * invAltura;
            double ryBase = v * cosP - sinP;
            double rzBase = v * sinP + cosP;
            double rzSinY = rzBase * sinY;
            double rzCosY = rzBase * cosY;
            int linhaOffset = py * LARGURA;
            boolean linhaSteve = isTerceiraPessoa && py > 55 && py < 165;

            for (int px = 0; px < LARGURA; px++) {
                double u = (px - meiaLargura) * invAltura;
                double dx = u * cosY + rzSinY;
                double dy = ryBase;
                double dz = -u * sinY + rzCosY;

                int mapX = baseMapX, mapY = baseMapY, mapZ = baseMapZ;
                double deltaX = (dx == 0) ? 1e30 : Math.abs(1.0 / dx);
                double deltaY = (dy == 0) ? 1e30 : Math.abs(1.0 / dy);
                double deltaZ = (dz == 0) ? 1e30 : Math.abs(1.0 / dz);
                int stepX = (dx < 0) ? -1 : 1;
                int stepY = (dy < 0) ? -1 : 1;
                int stepZ = (dz < 0) ? -1 : 1;
                double sideX = (dx < 0) ? (camX - mapX) * deltaX : (mapX + 1.0 - camX) * deltaX;
                double sideY = (dy < 0) ? (camY - mapY) * deltaY : (mapY + 1.0 - camY) * deltaY;
                double sideZ = (dz < 0) ? (camZ - mapZ) * deltaZ : (mapZ + 1.0 - camZ) * deltaZ;

                int face = 0;
                double dist = 0;
                double distParede = renderDistLocal + 10.0;
                boolean passouNaAgua = false;
                int corAgua = 0;
                double distAgua = 0;

                double fatorHoriz = Math.max(0.0, Math.min(1.0, 1.0 + dy * 1.2));
                int corPixel = cor(
                    (int)((110 + fatorHoriz * 55) * luzDia),
                    (int)((185 + fatorHoriz * 45) * luzDia),
                    (int)((245) * Math.max(0.26, luzDia))
                );
                double dotSol = dx * solX + dy * solY + dz * solZ;
                if (dotSol > 0.992) corPixel = 0xFFF275;
                else if (dotSol < -0.992) corPixel = 0xE8F1FF;

                for (int passo = 0; passo < maxPassos; passo++) {
                    if (sideX < sideY && sideX < sideZ) {
                        dist = sideX; sideX += deltaX; mapX += stepX; face = 0;
                    } else if (sideY < sideZ) {
                        dist = sideY; sideY += deltaY; mapY += stepY; face = 1;
                    } else {
                        dist = sideZ; sideZ += deltaZ; mapZ += stepZ; face = 2;
                    }

                    if (dist > renderDistLocal) break;
                    if (mapY < 0 || mapY >= altLocal) continue;

                    int lx = mapX - origX;
                    int lz = mapZ - origZ;
                    if (lx < 0 || lx >= 192 || lz < 0 || lz >= 192) break;
                    byte bloco = blocosCache[lx][mapY][lz];

                    if (bloco != 0) {
                        double hx = camX + dx * dist;
                        double hy = camY + dy * dist;
                        double hz = camZ + dz * dist;

                        int tx = (face == 0) ? ((int)(hz * 16) & 15) : ((int)(hx * 16) & 15);
                        int ty = (face == 1) ? ((int)(hz * 16) & 15) : ((int)(hy * 16) & 15);

                        int base = texturasLocal[bloco][tx + (ty << 4)];
                        if ((bloco == 7 || bloco == 9 || bloco == 16) && base == 0x87CEEB) continue;

                        if (bloco == 6) {
                            if (!passouNaAgua) {
                                passouNaAgua = true;
                                corAgua = base;
                                distAgua = dist;
                            }
                            continue;
                        }

                        distParede = dist;

                        double luzTocha = 0;
                        if (segurandoTocha) {
                            double d2 = (hx - steveX) * (hx - steveX) + (hy - steveY) * (hy - steveY) + (hz - steveZ) * (hz - steveZ);
                            if (d2 < 64.0) luzTocha = 1.0 - (Math.sqrt(d2) * 0.125);
                        }
                        for (int i = 0; i < listaTochas.size(); i++) {
                            int[] tPos = listaTochas.get(i);
                            double d2 = (hx - tPos[0] - 0.5) * (hx - tPos[0] - 0.5)
                                      + (hy - tPos[1] - 0.5) * (hy - tPos[1] - 0.5)
                                      + (hz - tPos[2] - 0.5) * (hz - tPos[2] - 0.5);
                            if (d2 < 81.0) {
                                double lt = 1.0 - (Math.sqrt(d2) / 9.0);
                                if (lt > luzTocha) luzTocha = lt;
                            }
                        }

                        double luzAmbiente = (hy > (altLocal * 0.5) + 8) ? 0.08 : luzDia;
                        double luzTotal = Math.max(luzAmbiente, luzTocha);
                        if (bloco == 16) luzTotal = 1.2;

                        double luzFace = (face == 1) ? 1.0 : (face == 0 ? 0.8 : 0.65);
                        double s = luzFace * luzTotal * (1.0 - dist * invRenderDist);
                        if (s < 0.06) s = 0.06;

                        double rBoost = 1.0 + luzTocha * 0.25;
                        double bDrop = 1.0 - luzTocha * 0.15;

                        int r = Math.min(255, (int)(((base >> 16) & 255) * s * rBoost));
                        int g = Math.min(255, (int)(((base >> 8) & 255) * s));
                        int b = Math.min(255, (int)((base & 255) * s * bDrop));
                        corPixel = (r << 16) | (g << 8) | b;
                        break;
                    }
                }
                double distMaisProxima = distParede;
                if (linhaSteve && px > 115 && px < 205) {
                    for (double t = 1.5; t <= Math.min(4.5, distMaisProxima); t += 0.14) {
                        int cSteve = steve.checarColisao(camX + dx * t, camY + dy * t, camZ + dz * t, cosNeg, sinNeg);
                        if (cSteve != 0) {
                            corPixel = cSteve;
                            distMaisProxima = t;
                            break;
                        }
                    }
                }

                for (int aIdx = 0; aIdx < listaAmigos.size(); aIdx++) {
                    Steve amigo = listaAmigos.get(aIdx);
                    double distA = Math.sqrt((amigo.x - camX)*(amigo.x - camX) + (amigo.y - camY)*(amigo.y - camY) + (amigo.z - camZ)*(amigo.z - camZ));
                    if (distA < distMaisProxima + 2.0) {
                        double cosA = Math.cos(-amigo.yaw), sinA = Math.sin(-amigo.yaw);
                        double tIni = Math.max(0.3, distA - 1.5);
                        double tFim = Math.min(distMaisProxima, distA + 1.5);
                        for (double t = tIni; t < tFim; t += 0.09) {
                            int cAmigo = amigo.checarColisao(camX + dx * t, camY + dy * t, camZ + dz * t, cosA, sinA);
                            if (cAmigo != 0) {
                                corPixel = cAmigo;
                                distMaisProxima = t;
                                break;
                            }
                        }
                    }
                }

                for (int mIdx = 0; mIdx < listaMobs.size(); mIdx++) {
                    Mob m = listaMobs.get(mIdx);
                    double distM = Math.sqrt((m.x - camX)*(m.x - camX) + (m.y - camY)*(m.y - camY) + (m.z - camZ)*(m.z - camZ));
                    if (distM < distMaisProxima + 2.0) {
                        double tIni = Math.max(0.3, distM - 2.0);
                        double tFim = Math.min(distMaisProxima, distM + 2.0);
                        for (double t = tIni; t < tFim; t += 0.09) {
                            int cMob = m.checarColisao(camX + dx * t, camY + dy * t, camZ + dz * t);
                            if (cMob != 0) {
                                corPixel = cMob;
                                distMaisProxima = t;
                                break;
                            }
                        }
                    }
                }

                for (int tIdx = 0; tIdx < listaTnts.size(); tIdx++) {
                    TntAtiva tnt = listaTnts.get(tIdx);
                    double distT = Math.hypot(tnt.x - camX, tnt.z - camZ);
                    if (distT < distMaisProxima + 1.0) {
                        double tIni = Math.max(0.3, distT - 0.8);
                        double tFim = Math.min(distMaisProxima, distT + 0.8);
                        for (double t = tIni; t < tFim; t += 0.14) {
                            int cTnt = tnt.checarColisao(camX + dx * t, camY + dy * t, camZ + dz * t);
                            if (cTnt != 0) {
                                corPixel = cTnt;
                                distMaisProxima = t;
                                break;
                            }
                        }
                    }
                }

                for (int fIdx = 0; fIdx < listaFlechas.size(); fIdx++) {
                    double[] f = listaFlechas.get(fIdx);
                    double distF = Math.sqrt((f[0]-camX)*(f[0]-camX) + (f[1]-camY)*(f[1]-camY) + (f[2]-camZ)*(f[2]-camZ));
                    if (distF < distMaisProxima) {
                        double pxF = camX + dx * distF - f[0];
                        double pyF = camY + dy * distF - f[1];
                        double pzF = camZ + dz * distF - f[2];
                        if (pxF*pxF + pyF*pyF + pzF*pzF < 0.025) {
                            corPixel = 0xE6D2A0;
                            distMaisProxima = distF;
                        }
                    }
                }

                if (passouNaAgua && distAgua < distMaisProxima) {
                    double sAgua = luzDia * (1.0 - distAgua * invRenderDist);
                    if (sAgua < 0.12) sAgua = 0.12;
                    int rA = (int)(((corAgua >> 16) & 255) * sAgua);
                    int gA = (int)(((corAgua >> 8) & 255) * sAgua);
                    int bA = (int)((corAgua & 255) * sAgua);

                    int rF = (corPixel >> 16) & 255;
                    int gF = (corPixel >> 8) & 255;
                    int bF = corPixel & 255;

                    int rFinal = (int)(rF * 0.55 + rA * 0.45);
                    int gFinal = (int)(gF * 0.55 + gA * 0.45);
                    int bFinal = (int)(bF * 0.55 + bA * 0.45);
                    corPixel = (rFinal << 16) | (gFinal << 8) | bFinal;
                }

                pixels[px + linhaOffset] = corPixel;
            }
        });

        if (!terceiraPessoa) {
            int balancoX = (int)(Math.cos(steve.tempoCaminhada) * 5);
            int balancoY = (int)(Math.abs(Math.sin(steve.tempoCaminhada)) * 6);
            byte itemId = hotbar[slotAtual];
            boolean temItem = modoCriativo || qtdItens[itemId] > 0;
            boolean ehBloco = (itemId < 16 || itemId == 17 || itemId == 19 || itemId == 22);

            for (int y = ALTURA - 72 + balancoY; y < ALTURA; y++) {
                int dyMao = y - (ALTURA - 72 + balancoY);
                int inicioX = LARGURA - 85 + balancoX + (dyMao / 3);
                for (int x = inicioX; x < inicioX + 34; x++) {
                    if (x >= 0 && x < LARGURA && y >= 0 && y < ALTURA) {
                        int corPele = (x == inicioX || y == ALTURA - 72 + balancoY) ? 0xA87E58 : 0xD2A679;
                        pixels[x + y * LARGURA] = corPele;
                    }
                }
            }

            if (temItem) {
                int itemX = LARGURA - 96 + balancoX;
                int itemY = ALTURA - 86 + balancoY;
                for (int iy = 0; iy < 26; iy++) {
                    for (int ix = 0; ix < 26; ix++) {
                        int px = itemX + ix, py = itemY + iy;
                        if (px >= 0 && px < LARGURA && py >= 0 && py < ALTURA) {
                            int tx = (ix * 16) / 26;
                            int ty = (iy * 16) / 26;
                            int corItem = texturas[itemId][tx + ty * 16];
                            if (corItem != 0x87CEEB || ehBloco) {
                                pixels[px + py * LARGURA] = corItem;
                            }
                        }
                    }
                }
            }
        }

        int cx = LARGURA / 2, cy = ALTURA / 2;
        for (int i = -4; i <= 4; i++) {
            pixels[(cx + i) + cy * LARGURA] = 0xFFFFFF;
            pixels[cx + (cy + i) * LARGURA] = 0xFFFFFF;
        }
    }
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);

        if (estadoJogo == 2) {
            g.setColor(new Color(38, 26, 18));
            g.fillRect(0, 0, getWidth(), getHeight());

            Clima.desenharIconeAutoSave(g, getWidth() / 2 - 18, getHeight() / 2 - 95, System.currentTimeMillis() * 0.008);

            g.setColor(Color.WHITE);
            g.setFont(new Font("Consolas", Font.BOLD, 26));
            String msg = "Carregando Mundo: " + mundoAtualNome + "...";
            int larguraTxt = g.getFontMetrics().stringWidth(msg);
            g.drawString(msg, (getWidth() - larguraTxt) / 2, getHeight() / 2 - 22);

            int barraW = 460, barraH = 26;
            int bx = (getWidth() - barraW) / 2;
            int by = getHeight() / 2;
            g.setColor(Color.DARK_GRAY);
            g.fillRect(bx, by, barraW, barraH);
            g.setColor(new Color(86, 180, 50));
            g.fillRect(bx + 2, by + 2, (int)((barraW - 4) * (progressoCarregamento / 100.0)), barraH - 4);
            g.setColor(Color.WHITE);
            g.drawRect(bx, by, barraW, barraH);

            g.setFont(new Font("Consolas", Font.BOLD, 16));
            String pct = progressoCarregamento + "%";
            g.drawString(pct, (getWidth() - g.getFontMetrics().stringWidth(pct)) / 2, by + 52);
            return;
        }

        if (estadoJogo != 3) return;

        g.drawImage(tela, 0, 0, getWidth(), getHeight(), null);

        boolean noBiomaNeve = (mundo != null && mundo.getBloco((int)Math.floor(steve.x), (int)Math.floor(steve.y + 1.2), (int)Math.floor(steve.z)) == 22);
        clima.desenhar(g, getWidth(), getHeight(), noBiomaNeve);

        if (animacaoAutoSave > 0) {
            Clima.desenharIconeAutoSave(g, getWidth() - 56, 18, animacaoAutoSave * 0.14);
            g.setColor(Color.WHITE);
            g.setFont(new Font("Consolas", Font.BOLD, 11));
            g.drawString("Salvando...", getWidth() - 125, 40);
        }

        if (!pausado && !inventarioAberto) {
            String turno = ehNoite() ? "NOITE" : "DIA";
            String statusRede = rede.ativo ? (" | LAN (" + (rede.jogadoresRemotos.size() + 1) + " jog.)") : "";
            byte itemSel = hotbar[slotAtual];
            String qtdTxt = modoCriativo ? "INF" : String.valueOf(qtdItens[itemSel]);
            g.setColor(Color.WHITE);
            g.setFont(new Font("Consolas", Font.BOLD, 14));
            g.drawString(String.format("FPS: %d | %s%s | XYZ: %.0f, %.0f, %.0f | %s (%s) | [E] Craft",
                    fpsAtual, turno, statusRede, steve.x, (ALTURA_MUNDO - steve.y), steve.z, nomesBlocos[itemSel], qtdTxt), 12, 22);

            if (steve.avisoLimiteAltura > 0) {
                g.setColor(new Color(255, 70, 70));
                g.setFont(new Font("Consolas", Font.BOLD, 20));
                String av = "LIMITE DE ALTURA ATINGIDO (128 BLOCOS) - IMPOSSIVEL ULTRAPASSAR!";
                g.drawString(av, (getWidth() - g.getFontMetrics().stringWidth(av)) / 2, 75);
            }

            int tamSlot = 38;
            int inicioX = (getWidth() - (9 * tamSlot)) / 2;
            int posY = getHeight() - 52;

            for (int i = 0; i < 10; i++) {
                g.setColor(i * 2 < steve.vida ? new Color(220, 30, 30) : new Color(60, 20, 20, 180));
                g.fillRect(inicioX + i * 16, posY - 22, 13, 13);

                g.setColor(i * 2 < steve.fome ? new Color(200, 120, 40) : new Color(60, 40, 20, 180));
                g.fillRect(inicioX + (9 * tamSlot) - 16 - i * 16, posY - 22, 13, 13);
            }

            for (int i = 0; i < 9; i++) {
                int sx = inicioX + i * tamSlot;
                byte idSlot = hotbar[i];
                int q = qtdItens[idSlot];
                g.setColor(i == slotAtual ? new Color(255, 255, 255, 210) : new Color(40, 40, 40, 170));
                g.fillRect(sx, posY, tamSlot - 4, tamSlot - 4);
                g.setColor(new Color(texturas[idSlot][8 + 8 * 16]));
                g.fillRect(sx + 6, posY + 6, tamSlot - 16, tamSlot - 16);
                g.setColor(Color.WHITE);
                g.setFont(new Font("Consolas", Font.BOLD, 10));
                g.drawString(String.valueOf(i + 1), sx + 3, posY + 11);
                if (!modoCriativo) {
                    g.drawString(String.valueOf(q), sx + 16, posY + 31);
                }
            }
        }
    }

    @Override
    public void run() {
        int frames = 0;
        long timer = System.currentTimeMillis();
        long ultimoTempo = System.nanoTime();
        double nsPorTick = 1_000_000_000.0 / 60.0;
        double delta = 0;

        while (true) {
            long agora = System.nanoTime();
            delta += (agora - ultimoTempo) / nsPorTick;
            ultimoTempo = agora;

            if (estadoJogo == 2) {
                long decorrido = System.currentTimeMillis() - inicioCarregamento;
                progressoCarregamento = Math.min(100, (int)(decorrido / 10));
                repaint();
                if (decorrido >= 100 && mundoPronto) {
                    renderizar();
                    estadoJogo = 3;
                    requestFocus();
                }
                try { Thread.sleep(20); } catch (Exception ignored) {}
            } else if (estadoJogo == 3 && !pausado && !inventarioAberto) {
                while (delta >= 1) {
                    atualizar();
                    delta--;
                }
                renderizar();
                repaint();
                frames++;
            } else {
                delta = 0;
                try { Thread.sleep(16); } catch (Exception ignored) {}
            }

            if (System.currentTimeMillis() - timer >= 1000) {
                fpsAtual = frames;
                frames = 0;
                timer += 1000;
            }
            Thread.yield();
        }
    }

    public static void main(String... args) {
        JFrame j = new JFrame("Minecraft 2 - demo v0.5");
        String caminhoIcone = new java.io.File("assets/icone.ico").exists() ? "assets/icone.ico" : "../assets/icone.ico";
        j.setIconImage(new ImageIcon(caminhoIcone).getImage());

        j.setUndecorated(true);
        Minecraft m = new Minecraft();
        j.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        j.add(m);
        j.setExtendedState(JFrame.MAXIMIZED_BOTH);
        j.setVisible(true);
        new Thread(m).start();

        if (args.length > 0 && args[0].endsWith(".mine2")) {
            String nome = new java.io.File(args[0]).getName().replace(".mine2", "");
            m.painelInicio.setVisible(false);
            m.iniciarCarregamentoMundo(nome, false);
        }
    }
}
