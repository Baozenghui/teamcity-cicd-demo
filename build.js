/**
 * 极简静态站点构建器 —— TeamCity 构建步骤调用它，产出 dist/ 目录。
 * 不依赖任何第三方包，保证 TeamCity agent 上零安装即可运行。
 */
const fs = require('fs');
const path = require('path');

const ROOT = __dirname;
const SRC = path.join(ROOT, 'src');
const DIST = path.join(ROOT, 'dist');

function walk(dir) {
  const out = [];
  for (const item of fs.readdirSync(dir, { withFileTypes: true })) {
    const full = path.join(dir, item.name);
    if (item.isDirectory()) out.push(...walk(full));
    else out.push(full);
  }
  return out;
}

function main() {
  console.log('[build] start');
  if (!fs.existsSync(SRC)) {
    console.error('[build] ERROR: src/ not found');
    process.exit(1);
  }
  fs.rmSync(DIST, { recursive: true, force: true });
  fs.mkdirSync(DIST, { recursive: true });

  const files = walk(SRC);
  let copied = 0;
  for (const f of files) {
    const rel = path.relative(SRC, f);
    const dest = path.join(DIST, rel);
    fs.mkdirSync(path.dirname(dest), { recursive: true });
    fs.copyFileSync(f, dest);
    copied++;
    console.log('[build] copied ' + rel);
  }

  // 生成构建信息
  const pkg = JSON.parse(fs.readFileSync(path.join(ROOT, 'package.json'), 'utf8'));
  const info = {
    name: pkg.name,
    version: pkg.version,
    buildNumber: process.env.BUILD_NUMBER || 'local',
    buildVcsNumber: process.env.BUILD_VCS_NUMBER || '',
    buildVcsRevision: process.env.BUILD_VCS_REVISION || '',
    builtAt: new Date().toISOString(),
    fileCount: copied,
  };
  fs.writeFileSync(
    path.join(DIST, 'build-info.json'),
    JSON.stringify(info, null, 2)
  );
  console.log('[build] build-info.json written');
  console.log('[build] done, ' + copied + ' files -> dist/');
}

main();
