// 读取 build-info.json 并填充页面
(function () {
  fetch('build-info.json')
    .then(function (r) { return r.json(); })
    .then(function (info) {
      document.getElementById('bn').textContent = info.buildNumber;
      document.getElementById('rev').textContent = info.buildVcsRevision || '(none)';
      document.getElementById('at').textContent = info.builtAt;
    })
    .catch(function () {
      document.getElementById('bn').textContent = '(no build-info)';
    });
})();
