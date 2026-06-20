// Remote Redstone — localhost control server
// Pure Node.js, zero dependencies. Stores a single on/off state in memory
// (optionally persisted to state.json) and exposes a tiny REST API plus a
// web dashboard. The Minecraft mod polls GET /state; the dashboard flips it.

const http = require("http");
const fs = require("fs");
const path = require("path");

const PORT = Number(process.env.PORT) || 8080;
const STATE_FILE = path.join(__dirname, "state.json");

// --- state ----------------------------------------------------------------

let state = { on: false, updatedAt: Date.now() };

// Restore last state across restarts (best-effort).
try {
	if (fs.existsSync(STATE_FILE)) {
		const saved = JSON.parse(fs.readFileSync(STATE_FILE, "utf8"));
		if (typeof saved.on === "boolean") state.on = saved.on;
	}
} catch (e) {
	console.warn("Could not read state.json:", e.message);
}

function setState(on) {
	state = { on: !!on, updatedAt: Date.now() };
	try {
		fs.writeFileSync(STATE_FILE, JSON.stringify(state));
	} catch (e) {
		console.warn("Could not write state.json:", e.message);
	}
	console.log(`[state] -> ${state.on ? "ON" : "OFF"}`);
	return state;
}

// --- helpers --------------------------------------------------------------

function sendJson(res, code, obj) {
	const body = JSON.stringify(obj);
	res.writeHead(code, {
		"Content-Type": "application/json",
		"Cache-Control": "no-store",
		// Permissive CORS so a separately-hosted dashboard could also talk to it.
		"Access-Control-Allow-Origin": "*",
		"Access-Control-Allow-Methods": "GET, POST, OPTIONS",
		"Access-Control-Allow-Headers": "Content-Type",
	});
	res.end(body);
}

const DASHBOARD = path.join(__dirname, "public", "index.html");

// --- server ---------------------------------------------------------------

const server = http.createServer((req, res) => {
	const url = new URL(req.url, `http://${req.headers.host}`);
	const route = url.pathname;
	const method = req.method.toUpperCase();

	if (method === "OPTIONS") {
		sendJson(res, 204, {});
		return;
	}

	// API ------------------------------------------------------------------

	// The mod polls this once per second.
	if (route === "/state" && method === "GET") {
		sendJson(res, 200, state);
		return;
	}

	if (route === "/toggle" && method === "POST") {
		sendJson(res, 200, setState(!state.on));
		return;
	}

	if (route === "/on" && method === "POST") {
		sendJson(res, 200, setState(true));
		return;
	}

	if (route === "/off" && method === "POST") {
		sendJson(res, 200, setState(false));
		return;
	}

	// Dashboard ------------------------------------------------------------

	if ((route === "/" || route === "/index.html") && method === "GET") {
		fs.readFile(DASHBOARD, (err, data) => {
			if (err) {
				res.writeHead(500, { "Content-Type": "text/plain" });
				res.end("Dashboard not found. Expected web/public/index.html");
				return;
			}
			res.writeHead(200, {
				"Content-Type": "text/html; charset=utf-8",
				"Cache-Control": "no-store",
			});
			res.end(data);
		});
		return;
	}

	res.writeHead(404, { "Content-Type": "text/plain" });
	res.end("Not found");
});

server.listen(PORT, () => {
	console.log("============================================");
	console.log(" Remote Redstone control server");
	console.log(`  Dashboard : http://localhost:${PORT}/`);
	console.log(`  State API : http://localhost:${PORT}/state`);
	console.log(`  Current   : ${state.on ? "ON" : "OFF"}`);
	console.log("============================================");
});
