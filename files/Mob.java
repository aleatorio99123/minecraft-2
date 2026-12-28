import java.util.Random;

public class Mob {
    public double x, y, z;
    public double yaw;
    public double velY = 0;
    public boolean noChao = false;
    public double tempoCaminhada = 0;
    public int tipo; // 0 = Porco, 1 = Zumbi, 2 = Creeper
    public int nivel = 1; // 1, 2 ou 3 (Boss)
    public int vida = 10;
    public int danoTimer = 0;
    public int pavioCreeper = 0;
    private int timerIA = 0;
    private boolean andando = false;

    public Mob(double x, double y, double z, int tipo) {
        this(x, y, z, tipo, 1);
    }

    public Mob(double x, double y, double z, int tipo, int nivel) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.tipo = tipo;
        this.nivel = nivel;

        if (tipo == 0) this.vida = 8;
        else if (tipo == 1) this.vida = 14;
        else if (tipo == 2) {
            this.vida = (nivel == 3) ? 60 : (nivel == 2 ? 24 : 14);
        }
    }

    public boolean atualizar(Steve steve, MundoInfinito mundo, Random rand) {
        if (danoTimer > 0) danoTimer--;
        double dxSteve = steve.x - x;
        double dzSteve = steve.z - z;
        double distSteve = Math.sqrt(dxSteve * dxSteve + dzSteve * dzSteve);
        double alcanceVisao = (tipo == 2 && nivel == 3) ? 28.0 : 18.0;

        if ((tipo == 1 || tipo == 2) && distSteve < alcanceVisao) {
            yaw = Math.atan2(dxSteve, dzSteve);
            andando = true;
        } else {
            timerIA--;
            if (timerIA <= 0) {
                timerIA = 40 + rand.nextInt(80);
                andando = rand.nextBoolean();
                if (andando) yaw += (rand.nextDouble() - 0.5) * 2.5;
            }
        }

        if (tipo == 2) {
            double distAtivar = (nivel == 3) ? 4.2 : 3.0;
            if (distSteve < distAtivar && Math.abs(steve.y - y) < 2.5) {
                pavioCreeper++;
                andando = false;
                if (pavioCreeper >= 75) {
                    return true;
                }
            } else if (pavioCreeper > 0) {
                pavioCreeper = Math.max(0, pavioCreeper - 2);
            }
        }

        double vel = 0.032;
        if ((tipo == 1 || tipo == 2) && distSteve < alcanceVisao) {
            vel = (tipo == 2 && nivel == 3) ? 0.055 : 0.048;
        }
        if (danoTimer > 0 && tipo == 0) vel = 0.09;

        double mx = andando ? Math.sin(yaw) * vel : 0;
        double mz = andando ? Math.cos(yaw) * vel : 0;

        boolean bateu = false;
        if (!colide(x + mx, y, z, mundo)) x += mx;
        else bateu = true;

        if (!colide(x, y, z + mz, mundo)) z += mz;
        else bateu = true;

        if (bateu && noChao) {
            velY = -0.21;
            noChao = false;
        }

        velY += 0.015;
        if (velY > 0.4) velY = 0.4;

        if (!colide(x, y + velY, z, mundo)) {
            y += velY;
            noChao = false;
        } else {
            if (velY > 0) noChao = true;
            velY = 0;
        }

        tempoCaminhada = andando ? tempoCaminhada + 0.2 : 0;
        return false;
    }

    private boolean colide(double nx, double ny, double nz, MundoInfinito mundo) {
        double escala = (tipo == 2 && nivel == 3) ? 1.5 : (tipo == 2 && nivel == 2 ? 1.2 : 1.0);
        double r = 0.3 * escala;
        int minX = (int) Math.floor(nx - r), maxX = (int) Math.floor(nx + r);
        int minY = (int) Math.floor(ny - 0.6 * escala), maxY = (int) Math.floor(ny + 0.75 * escala);
        int minZ = (int) Math.floor(nz - r), maxZ = (int) Math.floor(nz + r);

        for (int bx = minX; bx <= maxX; bx++) {
            for (int by = minY; by <= maxY; by++) {
                for (int bz = minZ; bz <= maxZ; bz++) {
                    if (by >= 0 && by < 128) {
                        byte b = mundo.getBloco(bx, by, bz);
                        if (b != 0 && b != 6 && b != 7 && b != 16) return true;
                    }
                }
            }
        }
        return false;
    }

    public int checarColisao(double rx, double ry, double rz) {
        double escala = (tipo == 2 && nivel == 3) ? 1.55 : (tipo == 2 && nivel == 2 ? 1.2 : 1.0);
        double dx = rx - x, dy = (ry - y) / escala, dz = rz - z;
        if (Math.abs(dx) > 0.75 * escala || Math.abs(dy) > 1.05 || Math.abs(dz) > 0.75 * escala) return 0;

        double cos = Math.cos(-yaw), sin = Math.sin(-yaw);
        double lx = (dx * cos + dz * sin) / escala;
        double lz = (-dx * sin + dz * cos) / escala;

        int flashDano = (danoTimer > 0) ? 0xFF3333 : 0;
        if (tipo == 2 && pavioCreeper > 0 && (pavioCreeper / 4) % 2 == 0) {
            flashDano = 0xFFFFFF;
        }

        if (tipo == 0) {
            if (Math.abs(lx) <= 0.30 && Math.abs(lz) <= 0.48 && dy >= -0.15 && dy <= 0.36) {
                if (flashDano != 0) return flashDano;
                return (Math.abs(lx) > 0.25) ? 0xD9828B : 0xF09EA7;
            }
            if (Math.abs(lx) <= 0.24 && lz > 0.32 && lz <= 0.66 && dy >= -0.36 && dy <= 0.06) {
                if (flashDano != 0) return flashDano;
                if (lz > 0.45 && lz <= 0.56 && dy >= -0.24 && dy <= -0.15 && Math.abs(lx) > 0.14) {
                    return (dy < -0.19) ? 0xFFFFFF : 0x222222;
                }
                if (lz > 0.58 && Math.abs(lx) <= 0.13 && dy >= -0.16 && dy <= 0.02) {
                    if (dy >= -0.10 && dy <= -0.04 && Math.abs(lx) >= 0.04 && Math.abs(lx) <= 0.09) return 0x7A3B42;
                    return 0xE3848E;
                }
                return 0xF5B0B8;
            }
            if (Math.abs(lx) <= 0.26 && Math.abs(lz) <= 0.42 && dy > 0.36 && dy <= 0.74) {
                if (flashDano != 0) return flashDano;
                return (dy > 0.64) ? 0xB8656E : 0xE08B94;
            }
        } else if (tipo == 1) {
            if (Math.abs(lx) <= 0.24 && Math.abs(lz) <= 0.24 && dy >= -0.84 && dy <= -0.38) {
                if (flashDano != 0) return flashDano;
                if (lz > 0.18 && dy >= -0.64 && dy <= -0.56 && Math.abs(lx) >= 0.05 && Math.abs(lx) <= 0.15) return 0x1A1A1A;
                return (Math.abs(lx) > 0.19) ? 0x3D6E2E : 0x4E8C3B;
            }
            if (Math.abs(lx) <= 0.26 && Math.abs(lz) <= 0.16 && dy > -0.38 && dy <= 0.25) {
                if (flashDano != 0) return flashDano;
                return ((int)((lx + dy) * 20) % 5 == 0) ? 0x3D6E2E : 0x008B8B;
            }
            if (Math.abs(lx) <= 0.24 && Math.abs(lz) <= 0.16 && dy > 0.25 && dy <= 0.86) {
                if (flashDano != 0) return flashDano;
                return (dy > 0.75) ? 0x2A2A2A : 0x3B2E7E;
            }
        } else if (tipo == 2) {
            int corCorpo = (nivel == 3) ? 0x990000 : (nivel == 2 ? 0x1E90FF : 0x32CD32);
            int corMancha = (nivel == 3) ? 0x660000 : (nivel == 2 ? 0x1060CC : 0x229922);
            int corDetalhe = (nivel == 3) ? 0x222222 : (nivel == 2 ? 0x0044AA : 0x1E7B1E);
            boolean mancha = (((int)Math.floor((lx + 1) * 12) + (int)Math.floor((dy + 1) * 12)) % 3 == 0);

            if (nivel == 3 && Math.abs(lx) <= 0.25 && Math.abs(lz) <= 0.25 && dy >= -0.96 && dy < -0.82)
                return flashDano != 0 ? flashDano : 0xFFD700;
            if (Math.abs(lx) <= 0.24 && Math.abs(lz) <= 0.24 && dy >= -0.82 && dy <= -0.38) {
                if (lz > 0.18) {
                    if (dy >= -0.70 && dy <= -0.60 && Math.abs(lx) >= 0.05 && Math.abs(lx) <= 0.14) return 0x111111;
                    if (dy > -0.58 && dy <= -0.44 && Math.abs(lx) <= 0.11) {
                        if (dy <= -0.52 && Math.abs(lx) <= 0.05) return 0x111111;
                        if (dy > -0.52 && Math.abs(lx) >= 0.04) return 0x111111;
                    }
                }
                return flashDano != 0 ? flashDano : (mancha ? corMancha : corCorpo);
            }
            if (Math.abs(lx) <= 0.18 && Math.abs(lz) <= 0.15 && dy > -0.38 && dy <= 0.45)
                return flashDano != 0 ? flashDano : (mancha ? corDetalhe : corCorpo);
            if (Math.abs(lx) <= 0.25 && Math.abs(lz) <= 0.25 && dy > 0.45 && dy <= 0.86)
                return flashDano != 0 ? flashDano : (mancha ? corMancha : corCorpo);
        }
        return 0;
    }
}
