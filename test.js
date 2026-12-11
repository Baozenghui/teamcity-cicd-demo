/**
 * 冒烟测试 —— TeamCity 构建步骤第二步。
 * 校验 build.js 产出的 dist/ 内容是否完整。
 */
const fs = require('fs');
const path = require('path');

const DIST = path.join(__dirname, 'dist');
let failed = 0;

function check(label, cond) {
  if (cond) {
    console.log('[test] PASS  ' + label);
  } else {
    console.log('[test] FAIL  ' + label);
    failed++;
  }
}

console.log('[test] start');
check('dist/ exists', fs.existsSync(DIST));
check('dist/index.html exists', fs.existsSync(path.join(DIST, 'index.html')));
check('dist/build-info.json exists', fs.existsSync(path.join(DIST, 'build-info.json')));

if (fs.existsSync(path.join(DIST, 'build-info.json'))) {
  const info = JSON.parse(fs.readFileSync(path.join(DIST, 'build-info.json'), 'utf8'));
  check('build-info has name', !!info.name);
  check('build-info has builtAt', !!info.builtAt);
  console.log('[test] build ' + info.buildNumber + ' @ ' + info.builtAt);
}

if (fs.existsSync(path.join(DIST, 'index.html'))) {
  const html = fs.readFileSync(path.join(DIST, 'index.html'), 'utf8');
  check('index.html non-empty', html.length > 50);
  check('index.html has <html', /<html/i.test(html));
}

console.log(failed === 0 ? '[test] ALL PASSED' : '[test] ' + failed + ' FAILED');
process.exit(failed === 0 ? 0 : 1);
