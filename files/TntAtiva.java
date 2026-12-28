import java.util.Random;

public class TntAtiva {
    public double x, y, z;
    public double vx, vy, vz;
    public int pavio = 120;

    public TntAtiva(double x, double y, double z, Random rand, double espalhamento) {
        this.x = x;
        this.y = y;
        this.z = z;
        double ang = rand.nextDouble() * Math.PI * 2;
        double forca = rand.nextDouble() * espalhamento;
        this.vx = Math.cos(ang) * forca;
        this.vz = Math.sin(ang) * forca;
        this.vy = -0.18 - rand.nextDouble() * 0.15;
    }

    public boolean atualizar(MundoInfinito mundo) {
        pavio--;
        vy += 0.015;

        if (!colide(x + vx, y, z, mundo)) x += vx;
        else vx *= -0.5;

        if (!colide(x, y, z + vz, mundo)) z += vz;
        else vz *= -0.5;

        if (!colide(x, y + vy, z, mundo)) {
            y += vy;
        } else {
            vy = 0;
            vx *= 0.7;
            vz *= 0.7;
        }
        return pavio <= 0;
    }

    private boolean colide(double nx, double ny, double nz, MundoInfinito mundo) {
        int bx = (int) Math.floor(nx);
        int by = (int) Math.floor(ny + 0.45);
        int bz = (int) Math.floor(nz);
        if (by < 0 || by >= MundoInfinito.ALTURA) return true;
        byte b = mundo.getBloco(bx, by, bz);
        return b != 0 && b != 6 && b != 7 && b != 16;
    }

    public int checarColisao(double rx, double ry, double rz) {
        if (Math.abs(rx - x) <= 0.45 && Math.abs(ry - y) <= 0.45 && Math.abs(rz - z) <= 0.45) {
            if ((pavio / 5) % 2 == 0) return 0xFFFFFF;
            return (Math.abs(ry - y) < 0.12) ? 0x111111 : 0xDC143C;
        }
        return 0;
    }
}
