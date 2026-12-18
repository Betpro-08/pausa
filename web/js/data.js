// Pausa web: catálogo de la tienda, rarezas, sobres y apps conocidas.
'use strict';

const RARITY = {
  COMUN: { id: 'COMUN', order: 0, label: 'Común', color: 0xFFA3A9B3 },
  RARO: { id: 'RARO', order: 1, label: 'Raro', color: 0xFF5BA8F5 },
  EPICO: { id: 'EPICO', order: 2, label: 'Épico', color: 0xFFB57BF5 },
  MITICO: { id: 'MITICO', order: 3, label: 'Mítico', color: 0xFFFF5E8A },
  LEGENDARIO: { id: 'LEGENDARIO', order: 4, label: 'Legendario', color: 0xFFF2C04D },
};
const RARITY_LIST = [RARITY.COMUN, RARITY.RARO, RARITY.EPICO, RARITY.MITICO, RARITY.LEGENDARIO];
const DROP_RARITIES = [RARITY.COMUN, RARITY.RARO, RARITY.EPICO, RARITY.MITICO];

function rarityFromPrice(p) {
  if (p <= 90) return RARITY.COMUN;
  if (p <= 220) return RARITY.RARO;
  if (p <= 350) return RARITY.EPICO;
  return RARITY.MITICO;
}

const TIERS = [
  { id: 'bronce', label: 'Sobre de bronce', short: 'Bronce', name: 'BRONCE', odds: [70, 25, 5, 0], fallback: 60 },
  { id: 'plata', label: 'Sobre de plata', short: 'Plata', name: 'PLATA', odds: [35, 42, 19, 4], fallback: 120 },
  { id: 'oro', label: 'Sobre de oro', short: 'Oro', name: 'ORO', odds: [8, 37, 37, 18], fallback: 250 },
  { id: 'diamante', label: 'Sobre de diamante', short: 'Diamante', name: 'DIAMANTE', odds: [0, 15, 45, 40], fallback: 400 },
];
const tierOf = id => TIERS.find(t => t.id === id);

const ITEMS = [];
function add(id, kind, name, price, extra = {}) {
  const it = Object.assign({ id, kind, name, price, tag: '' }, extra);
  if (!it.rarity) it.rarity = rarityFromPrice(price);
  ITEMS.push(it);
}
const solid = (id, kind, name, price, c) => add(id, kind, name, price, { skin: { colors: [c], animated: false }, tag: 'Liso' });
const grad = (id, kind, name, price, ...c) => add(id, kind, name, price, { skin: { colors: c, animated: false }, tag: 'Degradado' });
const anim = (id, kind, name, price, ...c) => add(id, kind, name, price, { skin: { colors: c, animated: true }, tag: 'Animado' });
const legend = (id, kind, name, price, ...c) => add(id, kind, name, price, { skin: { colors: c, animated: true }, tag: 'Animado', rarity: RARITY.LEGENDARIO });
const outfit = (id, name, price, rarity) => add(id, 'outfit', name, price, { tag: 'Conjunto', rarity: rarity || rarityFromPrice(price) });
const bg = (id, name, price, type, accent, colors, tag, rarity) => add(id, 'bg', name, price, { bg: { type, colors, accent }, tag, rarity: rarity || rarityFromPrice(price) });

// ---------- Cuerpo ----------
solid('menta', 'body', 'Menta', 0, 0xFF9BE7C4);
solid('cielo', 'body', 'Cielo', 60, 0xFF9CCBF2);
solid('lavanda', 'body', 'Lavanda', 60, 0xFFC7B8F5);
solid('limon', 'body', 'Limón', 60, 0xFFEDE58A);
solid('melocoton', 'body', 'Melocotón', 60, 0xFFF7C59F);
solid('rosa', 'body', 'Rosa', 60, 0xFFF4B6C8);
solid('coral', 'body', 'Coral', 70, 0xFFF29E8E);
solid('turquesa', 'body', 'Turquesa', 70, 0xFF7FDBDA);
solid('lila', 'body', 'Lila', 70, 0xFFE0B3F0);
solid('arena', 'body', 'Arena', 70, 0xFFE8D5B0);
solid('nube', 'body', 'Nube', 80, 0xFFE9ECF2);
solid('grafito', 'body', 'Grafito', 90, 0xFF6B7280);
solid('cereza', 'body', 'Cereza', 90, 0xFFE5697A);
solid('oliva', 'body', 'Oliva', 80, 0xFFB5C98A);
solid('mandarina', 'body', 'Mandarina', 80, 0xFFF8B26A);
solid('indigo', 'body', 'Índigo', 90, 0xFF8E9BF5);
grad('amanecer', 'body', 'Amanecer', 180, 0xFFFFD3A5, 0xFFF59EB3);
grad('algodon', 'body', 'Algodón', 180, 0xFFF9C6DF, 0xFFA9D6F5);
grad('bosque_g', 'body', 'Bosque', 180, 0xFFB9F2CF, 0xFF5FB98A);
grad('atardecer', 'body', 'Atardecer', 200, 0xFFFFC077, 0xFFB98AE8);
grad('hielo', 'body', 'Hielo', 200, 0xFFE8F7FF, 0xFF8EC9F0);
grad('uva', 'body', 'Uva', 200, 0xFFD7B8FF, 0xFF8A6FD9);
grad('limamenta', 'body', 'Lima menta', 180, 0xFFF0F59A, 0xFF8BE3C0);
grad('fuego_g', 'body', 'Brasa', 220, 0xFFFFD166, 0xFFEF6F6C);
anim('arcoiris', 'body', 'Arcoíris', 450, 0xFFFF9AA2, 0xFFFFDAC1, 0xFFE2F0CB, 0xFFB5EAD7, 0xFFC7CEEA);
anim('aurora', 'body', 'Aurora', 320, 0xFF9BE7C4, 0xFF8EC9F0, 0xFFB79CF2);
anim('lava', 'body', 'Lava', 320, 0xFFFF7B54, 0xFFFFB26B, 0xFFFFD56F);
anim('galaxia', 'body', 'Galaxia', 500, 0xFF6C63FF, 0xFFB15EFF, 0xFFFF7EB6);
anim('sirena', 'body', 'Sirena', 340, 0xFF6EE7D8, 0xFF6EA8FF, 0xFFC9A7FF);
anim('holo', 'body', 'Holográfico', 550, 0xFFFFD1F7, 0xFFC7F9FF, 0xFFFFF5C2, 0xFFD6FFD9);
legend('oro', 'body', 'Oro líquido', 1200, 0xFFFFE08A, 0xFFE8A93B, 0xFFFFF4C9, 0xFFC98A1E);
legend('nebulosa', 'body', 'Nebulosa', 1400, 0xFF3A2C8F, 0xFFB14FD6, 0xFFFF7EB6, 0xFF4FB7FF);

// ---------- Ojos ----------
solid('noche', 'eyes', 'Noche', 0, 0xFF15171B);
solid('oceano', 'eyes', 'Océano', 40, 0xFF2F6FD6);
solid('bosque', 'eyes', 'Bosque', 40, 0xFF1F7A55);
solid('violeta', 'eyes', 'Violeta', 40, 0xFF7A4BD1);
solid('ambar', 'eyes', 'Ámbar', 40, 0xFFB9770E);
solid('rubi', 'eyes', 'Rubí', 50, 0xFFC0392B);
solid('turquesa_o', 'eyes', 'Turquesa', 50, 0xFF159A9C);
solid('miel', 'eyes', 'Miel', 50, 0xFFD4A017);
solid('rosa_o', 'eyes', 'Fucsia', 50, 0xFFD6336C);
solid('plata', 'eyes', 'Plata', 60, 0xFF8A94A6);
grad('galaxia_o', 'eyes', 'Galaxia', 120, 0xFF7B61FF, 0xFF1B1464);
grad('fuego_o', 'eyes', 'Fuego', 120, 0xFFFFB347, 0xFFD7263D);
grad('hielo_o', 'eyes', 'Hielo', 120, 0xFFA0E9FF, 0xFF1E6091);
grad('hoja_o', 'eyes', 'Hoja', 120, 0xFFB8F2A0, 0xFF1F7A55);
anim('arcoiris_o', 'eyes', 'Arcoíris', 260, 0xFFFF5F6D, 0xFFFFC371, 0xFF47CF73, 0xFF3A7BD5, 0xFF9D50BB);
anim('prisma_o', 'eyes', 'Prisma', 380, 0xFF00C9FF, 0xFF92FE9D, 0xFFF78CA0);
legend('estelar_o', 'eyes', 'Estelar', 1000, 0xFFFFFFFF, 0xFFFFD86B, 0xFF6BE3FF, 0xFFB98CFF);

// ---------- Accesorios ----------
add('ninguno', 'acc', 'Ninguno', 0);
add('brote', 'acc', 'Brote', 0);
add('gafas', 'acc', 'Gafas', 80);
add('lazo', 'acc', 'Lazo', 80);
add('gorro', 'acc', 'Gorro', 120);
add('bufanda', 'acc', 'Bufanda', 120);
add('flor', 'acc', 'Flor', 120);
add('pajarita', 'acc', 'Pajarita', 120);
add('estrella', 'acc', 'Estrella', 140);
add('antenas', 'acc', 'Antenas', 240);
add('cuernitos', 'acc', 'Cuernitos', 260);
add('auriculares', 'acc', 'Auriculares', 280);
add('copa', 'acc', 'Chistera', 400);
add('aureola', 'acc', 'Aureola', 450);
add('corona', 'acc', 'Corona', 550);
add('halo_fuego', 'acc', 'Halo de fuego', 1200, { tag: 'Animado', rarity: RARITY.LEGENDARIO });

// ---------- Ropa ----------
outfit('ninguna', 'Sin ropa', 0);
outfit('pijama', 'Pijama', 80);
outfit('chandal', 'Chándal', 90);
outfit('futbol', 'Futbolista', 160);
outfit('basket', 'Baloncesto', 160);
outfit('medico', 'Médico', 180);
outfit('chef', 'Chef', 180);
outfit('bombero', 'Bombero', 300);
outfit('pirata', 'Pirata', 300);
outfit('astronauta', 'Astronauta', 450);
outfit('mago', 'Mago', 450);
outfit('heroe', 'Superhéroe', 500);
outfit('realeza', 'Realeza', 1200, RARITY.LEGENDARIO);
outfit('dragon', 'Dragón', 1400, RARITY.LEGENDARIO);
outfit('cosmico', 'Cósmico', 1500, RARITY.LEGENDARIO);

// ---------- Fondos ----------
bg('bg_noche', 'Noche', 0, 'solid', 0xFF9BE7C4, [0xFF0D0E11], 'Liso');
bg('bg_grafito', 'Grafito', 40, 'solid', 0xFF9BE7C4, [0xFF1A1C21], 'Liso');
bg('bg_medianoche', 'Medianoche', 50, 'solid', 0xFF8EC9F0, [0xFF0B1426], 'Liso');
bg('bg_pino', 'Pino', 50, 'solid', 0xFF9BE7C4, [0xFF0C1A14], 'Liso');
bg('bg_ciruela', 'Ciruela', 50, 'solid', 0xFFC7B8F5, [0xFF1A1024], 'Liso');
bg('bg_vino', 'Vino', 50, 'solid', 0xFFF4B6C8, [0xFF220E14], 'Liso');
bg('bg_cafe', 'Café', 50, 'solid', 0xFFE8D5B0, [0xFF1C1510], 'Liso');
bg('bg_oceano', 'Abismo', 60, 'solid', 0xFF7FDBDA, [0xFF06181C], 'Liso');
bg('bg_g_crepusculo', 'Crepúsculo', 130, 'gradient', 0xFFF59EB3, [0xFF1B1030, 0xFF0D0E11], 'Degradado');
bg('bg_g_mar', 'Mar profundo', 130, 'gradient', 0xFF8EC9F0, [0xFF0A2236, 0xFF06090F], 'Degradado');
bg('bg_g_selva', 'Selva', 130, 'gradient', 0xFF9BE7C4, [0xFF0E2A1E, 0xFF070C0A], 'Degradado');
bg('bg_g_brasas', 'Brasas', 140, 'gradient', 0xFFFFB26B, [0xFF2A120A, 0xFF0D0908], 'Degradado');
bg('bg_g_lila', 'Niebla lila', 140, 'gradient', 0xFFC7B8F5, [0xFF231C38, 0xFF0D0E11], 'Degradado');
bg('bg_aurora', 'Aurora boreal', 350, 'aurora', 0xFF9BE7C4, [0xFF06100F, 0xFF3BE8B0, 0xFF5B8CFF, 0xFFB16CF5], 'Animado');
bg('bg_hojas', 'Hojas al viento', 250, 'leaves', 0xFF9BE7C4, [0xFF0C1410, 0xFF6FCF97, 0xFFB5C98A, 0xFFE8C66A], 'Animado');
bg('bg_nieve', 'Nevada', 220, 'snow', 0xFFFFFFFF, [0xFF0B1220, 0xFFFFFFFF], 'Animado');
bg('bg_lluvia', 'Lluvia', 220, 'rain', 0xFF8EC9F0, [0xFF0A0F16, 0xFF8EC9F0], 'Animado');
bg('bg_estrellas', 'Cielo estrellado', 250, 'stars', 0xFFF2D06B, [0xFF070914, 0xFFFFFFFF, 0xFFF2D06B], 'Animado');
bg('bg_burbujas', 'Burbujas', 250, 'bubbles', 0xFF7FDBDA, [0xFF061519, 0xFF7FDBDA], 'Animado');
bg('bg_luciernagas', 'Luciérnagas', 300, 'fireflies', 0xFFF2E36B, [0xFF0A120C, 0xFFF2E36B], 'Animado');
bg('bg_circuito', 'Circuito', 400, 'circuit', 0xFF3BE8B0, [0xFF06100D, 0xFF3BE8B0], 'Animado');
bg('bg_circuito_azul', 'Circuito neón', 420, 'circuit', 0xFF5BC8FF, [0xFF050A14, 0xFF5BC8FF], 'Animado');
bg('bg_confeti', 'Confeti', 280, 'confetti', 0xFFF4B6C8, [0xFF0D0E11, 0xFF9BE7C4, 0xFFF4B6C8, 0xFFF2D06B, 0xFF8EC9F0], 'Animado');
bg('bg_olas', 'Olas', 280, 'waves', 0xFF7FDBDA, [0xFF07131A, 0xFF7FDBDA, 0xFF5B8CFF], 'Animado');
bg('bg_petalos', 'Pétalos', 300, 'petals', 0xFFF4B6C8, [0xFF140C12, 0xFFF4B6C8, 0xFFFFD1E3], 'Animado');
bg('bg_geometria', 'Geometría', 300, 'geo', 0xFFC7B8F5, [0xFF0E0D16, 0xFFC7B8F5, 0xFF9BE7C4, 0xFFF2D06B], 'Animado');
bg('bg_datos', 'Lluvia de datos', 350, 'matrix', 0xFF3BE8B0, [0xFF030806, 0xFF3BE8B0], 'Animado');
bg('bg_corazones', 'Corazones', 260, 'hearts', 0xFFF29E8E, [0xFF140B0D, 0xFFF29E8E, 0xFFF4B6C8], 'Animado');
bg('bg_galaxia', 'Galaxia espiral', 1500, 'galaxy', 0xFFB79CFF, [0xFF05040E, 0xFFB79CFF, 0xFFFF7EB6, 0xFF6BE3FF], 'Animado', RARITY.LEGENDARIO);
bg('bg_oro', 'Polvo de oro', 1200, 'fireflies', 0xFFFFD86B, [0xFF0F0B04, 0xFFFFD86B], 'Animado', RARITY.LEGENDARIO);

const itemById = id => ITEMS.find(i => i.id === id);
const KIND_NAMES = { body: 'Cuerpo', eyes: 'Ojos', acc: 'Accesorio', outfit: 'Ropa', bg: 'Fondo' };
const ANIMATED_ACC = new Set(['halo_fuego']);
const ANIMATED_OUTFITS = new Set(['realeza', 'dragon', 'cosmico']);
const lookMoving = l => l.body.animated || l.eyes.animated || ANIMATED_ACC.has(l.acc) || ANIMATED_OUTFITS.has(l.outfit);

// Apps que se pueden limitar: nombre y enlace para abrirlas desde Pausa.
const KNOWN_APPS = [
  ['Instagram', 'instagram://'], ['TikTok', 'snssdk1233://'], ['YouTube', 'youtube://'], ['X', 'twitter://'],
  ['WhatsApp', 'whatsapp://'], ['Facebook', 'fb://'], ['Snapchat', 'snapchat://'], ['Reddit', 'reddit://'],
  ['Threads', 'barcelona://'], ['Twitch', 'twitch://'], ['Netflix', 'nflx://'], ['Pinterest', 'pinterest://'],
  ['Telegram', 'tg://'], ['Discord', 'discord://'], ['BeReal', 'bereal://'], ['Spotify', 'spotify://'],
];
const schemeFor = name => (KNOWN_APPS.find(a => a[0].toLowerCase() === String(name).toLowerCase()) || [])[1] || '';
