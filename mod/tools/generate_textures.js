// Generates the 16x16 block textures for Remote Redstone (no image libraries needed).
// Run:  node tools/generate_textures.js
// Outputs: src/main/resources/assets/remoteredstone/textures/block/{remote_redstone_block,remote_redstone_block_on}.png

const fs = require("fs");
const path = require("path");
const zlib = require("zlib");

const SIZE = 16;
const OUT_DIR = path.join(__dirname, "..", "src", "main", "resources",
	"assets", "remoteredstone", "textures", "block");

// Deterministic pseudo-random so textures are reproducible.
function makeRng(seed) {
	let s = seed >>> 0;
	return () => {
		s = (s * 1664525 + 1013904223) >>> 0;
		return s / 0xffffffff;
	};
}

function clamp(v) {
	return Math.max(0, Math.min(255, Math.round(v)));
}

// Builds an RGBA buffer for a "powered redstone block" look.
function buildPixels(on) {
	const rng = makeRng(on ? 1337 : 42);
	const buf = Buffer.alloc(SIZE * SIZE * 4);

	// Base palette: dim maroon when off, bright glowing red when on.
	const base = on ? [196, 28, 28] : [86, 16, 16];
	const groutDark = on ? [120, 12, 12] : [44, 8, 8];

	for (let y = 0; y < SIZE; y++) {
		for (let x = 0; x < SIZE; x++) {
			const i = (y * SIZE + x) * 4;

			// 4x4 cells of "gems" separated by darker grout lines.
			const onGrout = x % 4 === 0 || y % 4 === 0;
			let col = onGrout ? groutDark.slice() : base.slice();

			// Per-pixel speckle for a crystalline feel.
			const n = (rng() - 0.5) * (on ? 70 : 34);
			col = col.map(c => c + n);

			// Soft radial glow toward the centre when powered.
			if (on) {
				const dx = x - 7.5, dy = y - 7.5;
				const d = Math.sqrt(dx * dx + dy * dy);
				const glow = Math.max(0, 1 - d / 11) * 60;
				col[0] += glow; col[1] += glow * 0.45; col[2] += glow * 0.45;
			}

			// 1px dark bevel border.
			if (x === 0 || y === 0 || x === SIZE - 1 || y === SIZE - 1) {
				col = col.map(c => c * 0.5);
			}

			buf[i] = clamp(col[0]);
			buf[i + 1] = clamp(col[1]);
			buf[i + 2] = clamp(col[2]);
			buf[i + 3] = 255;
		}
	}
	return buf;
}

function chunk(type, data) {
	const len = Buffer.alloc(4);
	len.writeUInt32BE(data.length, 0);
	const typeBuf = Buffer.from(type, "ascii");
	const crc = Buffer.alloc(4);
	crc.writeUInt32BE(zlib.crc32(Buffer.concat([typeBuf, data])) >>> 0, 0);
	return Buffer.concat([len, typeBuf, data, crc]);
}

function encodePng(pixels) {
	const sig = Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]);

	const ihdr = Buffer.alloc(13);
	ihdr.writeUInt32BE(SIZE, 0);
	ihdr.writeUInt32BE(SIZE, 4);
	ihdr[8] = 8;   // bit depth
	ihdr[9] = 6;   // colour type RGBA
	ihdr[10] = 0;  // compression
	ihdr[11] = 0;  // filter
	ihdr[12] = 0;  // interlace

	// Raw scanlines: each row prefixed with filter byte 0.
	const raw = Buffer.alloc(SIZE * (SIZE * 4 + 1));
	for (let y = 0; y < SIZE; y++) {
		raw[y * (SIZE * 4 + 1)] = 0;
		pixels.copy(raw, y * (SIZE * 4 + 1) + 1, y * SIZE * 4, (y + 1) * SIZE * 4);
	}
	const idat = zlib.deflateSync(raw);

	return Buffer.concat([
		sig,
		chunk("IHDR", ihdr),
		chunk("IDAT", idat),
		chunk("IEND", Buffer.alloc(0)),
	]);
}

fs.mkdirSync(OUT_DIR, { recursive: true });
fs.writeFileSync(path.join(OUT_DIR, "remote_redstone_block.png"), encodePng(buildPixels(false)));
fs.writeFileSync(path.join(OUT_DIR, "remote_redstone_block_on.png"), encodePng(buildPixels(true)));
console.log("Wrote textures to", OUT_DIR);
