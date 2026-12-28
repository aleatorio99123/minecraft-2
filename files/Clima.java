import java.awt.*;
import java.util.Random;

public class Clima {
    public boolean chovendo = false;
    private int timerClima = 3600; // Comeca ensolarado por 60s
    private final int QTD_GOTAS = 110;
    private final int[] gx = new int[QTD_GOTAS];
    private final int[] gy = new int[QTD_GOTAS];
    private final int[] gvel = new int[QTD_GOTAS];
    private final Random rand = new Random();

    public Clima(int largTela, int altTela) {
        for (int i = 0; i < QTD_GOTAS; i++) {
            gx[i] = rand.nextInt(Math.max(800, largTela));
            gy[i] = rand.nextInt(Math.max(600, altTela));
            gvel[i] = 9 + rand.nextInt(7);
        }
    }

    public void atualizar(int largTela, int altTela) {
        timerClima--;
        if (timerClima <= 0) {
            chovendo = !chovendo;
            timerClima = chovendo ? (1800 + rand.nextInt(2400)) : (3600 + rand.nextInt(4800));
        }
        if (!chovendo) return;

        for (int i = 0; i < QTD_GOTAS; i++) {
            gy[i] += gvel[i];
            gx[i] -= 2; // Vento leve
            if (gy[i] > altTela) {
                gy[i] = -10;
                gx[i] = rand.nextInt(Math.max(1, largTela));
            }
            if (gx[i] < 0) gx[i] += largTela;
        }
    }

    public void desenhar(Graphics g, int largTela, int altTela, boolean biomaNeve) {
        if (!chovendo) return;
        Graphics2D g2 = (Graphics2D) g;
        g2.setColor(new Color(20, 30, 50, 45));
        g2.fillRect(0, 0, largTela, altTela);

        for (int i = 0; i < QTD_GOTAS; i++) {
            if (biomaNeve) {
                g2.setColor(new Color(245, 250, 255, 210));
                g2.fillOval(gx[i], gy[i], 5, 5);
            } else {
                g2.setColor(new Color(120, 175, 255, 165));
                g2.drawLine(gx[i], gy[i], gx[i] - 3, gy[i] + 12);
            }
        }
    }

    // Desenha o bloco de grama estilo icone girando no canto durante o Auto-Save
    public static void desenharIconeAutoSave(Graphics g, int x, int y, double angulo) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.translate(x + 18, y + 18);
        double escalaX = Math.cos(angulo); // Efeito de giro 3D horizontal
        g2.scale(Math.max(0.15, Math.abs(escalaX)), 1.0);

        // Terra do bloco
        g2.setColor(new Color(134, 96, 67));
        g2.fillRect(-14, -14, 28, 28);
        // Camada de grama no topo
        g2.setColor(new Color(86, 175, 52));
        g2.fillRect(-14, -14, 28, 9);
        g2.fillRect(-10, -5, 5, 4);
        g2.fillRect(3, -5, 6, 3);
        // Borda pixelada
        g2.setColor(Color.BLACK);
        g2.drawRect(-14, -14, 28, 28);
        g2.dispose();
    }
}
