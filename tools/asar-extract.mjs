import fs from 'node:fs';
import path from 'node:path';

// Expands an Electron app.asar archive into a normal directory tree.
//
// Usage: node asar-extract.mjs <app.asar> <out-dir> [app.asar.unpacked]
//
// Files flagged "unpacked" in the ASAR header are copied from the Electron
// app.asar.unpacked directory, exactly like Electron does at runtime. The
// script only reads the official archive and never modifies it.

const [asarPath, outDir, unpackedDir] = process.argv.slice(2);

if (!asarPath || !outDir) {
  console.error('usage: node asar-extract.mjs <app.asar> <out-dir> [app.asar.unpacked]');
  process.exit(2);
}

const fd = fs.openSync(asarPath, 'r');
const prefix = Buffer.alloc(16);
fs.readSync(fd, prefix, 0, 16, 0);
const a = prefix.readUInt32LE(0);
const b = prefix.readUInt32LE(4);
const d = prefix.readUInt32LE(12);
if (a !== 4) throw new Error(`unexpected asar prefix ${a}`);
if (d > 256 * 1024 * 1024) throw new Error(`unreasonable asar header size ${d}`);
const headerLength = d;
const dataBase = 8 + b;
const header = Buffer.alloc(headerLength);
fs.readSync(fd, header, 0, headerLength, 16);
const json = JSON.parse(header.toString('utf8'));
const root = json.files;
const outRoot = path.resolve(outDir);
const unpackedRoot = unpackedDir ? path.resolve(unpackedDir) : null;

function inside(rootPath, target) {
  const rel = path.relative(rootPath, target);
  return rel === '' || (!rel.startsWith('..') && !path.isAbsolute(rel));
}

function mkdirp(dir) {
  fs.mkdirSync(dir, { recursive: true, mode: 0o755 });
}

function writeRange(srcFd, offsetBytes, sizeBytes, dest, position) {
  const chunk = Buffer.allocUnsafe(1024 * 1024);
  let left = sizeBytes;
  let out = position;
  while (left > 0) {
    const want = Math.min(chunk.length, left);
    const read = fs.readSync(srcFd, chunk, 0, want, out);
    if (read <= 0) throw new Error(`short read at ${out}`);
    fs.writeSync(dest, chunk, 0, read);
    out += read;
    left -= read;
  }
}

let files = 0;
let dirs = 0;
let bytes = 0;
let copiedUnpacked = 0;
let lastReport = Date.now();

function walk(node, current) {
  for (const [name, entry] of Object.entries(node)) {
    const rel = current ? `${current}/${name}` : name;
    const dest = path.resolve(outRoot, rel);
    if (!inside(outRoot, dest)) {
      throw new Error(`unsafe asar entry ${rel}`);
    }
    if (entry.files) {
      mkdirp(dest);
      dirs += 1;
      walk(entry.files, rel);
      continue;
    }
    if (entry.link) {
      // The official archive has no link entries; ignore them rather than
      // creating links that could point outside the app directory.
      continue;
    }
    mkdirp(path.dirname(dest));
    if (entry.unpacked) {
      if (!unpackedRoot) throw new Error(`missing unpacked directory for ${rel}`);
      const source = path.resolve(unpackedRoot, rel);
      if (!inside(unpackedRoot, source) || !fs.existsSync(source)) {
        throw new Error(`unpacked file not found: ${rel}`);
      }
      fs.copyFileSync(source, dest);
      const sourceMode = fs.statSync(source).mode & 0o777;
      if (sourceMode & 0o111) {
        fs.chmodSync(dest, 0o755);
      }
      copiedUnpacked += 1;
      bytes += fs.statSync(dest).size;
    } else {
      const size = Number(entry.size || 0);
      const offset = Number(entry.offset || 0);
      const out = fs.openSync(dest, 'w', 0o644);
      try {
        writeRange(fd, offset, size, out, dataBase + offset);
      } finally {
        fs.closeSync(out);
      }
      bytes += size;
    }
    files += 1;
    if (Date.now() - lastReport > 2000) {
      lastReport = Date.now();
      console.log(`${files} files, ${(bytes / 1048576).toFixed(0)} MiB`);
    }
  }
}

walk(root, '');
fs.closeSync(fd);

// Electron does not store Unix mode bits in the archive. Restore the few
// executables the agents need by checking the ELF magic on unpacked files.
function restoreExecBits(dir) {
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    const full = path.join(dir, entry.name);
    if (entry.isDirectory()) {
      restoreExecBits(full);
      continue;
    }
    if (!entry.isFile()) continue;
    let executable = entry.name === 'spawn-helper' || entry.name === 'claude' ||
      entry.name === 'landlock-run';
    if (!executable) {
      try {
        const handle = fs.openSync(full, 'r');
        const magic = Buffer.alloc(4);
        const read = fs.readSync(handle, magic, 0, 4, 0);
        fs.closeSync(handle);
        executable = read === 4 && magic[0] === 0x7f && magic[1] === 0x45 &&
          magic[2] === 0x4c && magic[3] === 0x46;
      } catch {
        executable = false;
      }
    }
    if (executable) {
      try {
        fs.chmodSync(full, 0o755);
      } catch {
        // Read-only filesystems are fine; the launcher chmods as needed.
      }
    }
  }
}

if (unpackedRoot && fs.existsSync(unpackedRoot)) {
  restoreExecBits(unpackedRoot);
}

console.log(
  `done: ${files} files (${copiedUnpacked} unpacked), ${dirs} directories, ` +
  `${(bytes / 1048576).toFixed(1)} MiB`
);
