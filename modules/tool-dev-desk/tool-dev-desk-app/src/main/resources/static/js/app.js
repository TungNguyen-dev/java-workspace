(function () {
  'use strict';

  var STORE_PREFIX = 'devdesk:';
  var COLLAPSED_KEY = STORE_PREFIX + 'sidebar-collapsed';

  function storage() {
    try {
      return window.localStorage;
    } catch (e) {
      return null;
    }
  }

  function readStore(key) {
    try {
      var s = storage();
      return s ? s.getItem(key) : null;
    } catch (e) {
      return null;
    }
  }

  function writeStore(key, value) {
    try {
      var s = storage();
      if (!s) return;
      if (value === null) s.removeItem(key);
      else s.setItem(key, value);
    } catch (e) {
      // storage unavailable; the form still works without remembered values
    }
  }

  function flash(button, text) {
    var original = button.dataset.label || button.textContent;
    button.dataset.label = original;
    button.textContent = text;
    window.setTimeout(function () {
      button.textContent = original;
    }, 1500);
  }

  function copyText(text, button) {
    var done = function () {
      flash(button, 'Copied');
    };
    if (navigator.clipboard && navigator.clipboard.writeText) {
      navigator.clipboard.writeText(text).then(done, function () {
        flash(button, 'Copy failed');
      });
      return;
    }
    var ta = document.createElement('textarea');
    ta.value = text;
    ta.style.position = 'fixed';
    ta.style.opacity = '0';
    document.body.appendChild(ta);
    ta.select();
    try {
      document.execCommand('copy');
      done();
    } catch (e) {
      flash(button, 'Copy failed');
    }
    document.body.removeChild(ta);
  }

  function elementText(el) {
    return el.value !== undefined ? el.value : el.textContent;
  }

  function tableToTsv(table) {
    return Array.prototype.map
      .call(table.querySelectorAll('tr'), function (tr) {
        return Array.prototype.map
          .call(tr.children, function (c) {
            return c.textContent.replace(/[\t\r\n]+/g, ' ');
          })
          .join('\t');
      })
      .join('\n');
  }

  function initRunState(root) {
    root.querySelectorAll('form[data-tool-id]').forEach(function (form) {
      var button = form.querySelector('[data-run]');
      form.addEventListener('submit', function (e) {
        if (form.dataset.running === 'true') {
          e.preventDefault();
          return;
        }
        form.dataset.running = 'true';
        form.setAttribute('aria-busy', 'true');
        if (!button) return;
        var label = button.querySelector('.btn-label') || button;
        var started = Date.now();
        // Disable after the submit event so the button value is not dropped from the request.
        window.setTimeout(function () {
          button.disabled = true;
          button.classList.add('is-running');
        }, 0);
        label.textContent = 'Running… 0s';
        window.setInterval(function () {
          label.textContent = 'Running… ' + Math.floor((Date.now() - started) / 1000) + 's';
        }, 1000);
      });
    });
  }

  function initPageShow() {
    window.addEventListener('pageshow', function (e) {
      if (!e.persisted) return;
      document.querySelectorAll('form[data-tool-id]').forEach(function (form) {
        form.dataset.running = 'false';
        form.removeAttribute('aria-busy');
        var button = form.querySelector('[data-run]');
        if (button) {
          button.disabled = false;
          button.classList.remove('is-running');
          var label = button.querySelector('.btn-label');
          if (label) label.textContent = '▶ Run';
        }
      });
    });
  }

  function initShortcuts() {
    document.addEventListener('keydown', function (e) {
      if ((e.metaKey || e.ctrlKey) && e.key === 'Enter') {
        var form = e.target.closest && e.target.closest('form[data-tool-id]');
        if (form) {
          e.preventDefault();
          if (form.requestSubmit) form.requestSubmit();
          else form.submit();
        }
        return;
      }
      if (e.key === '/' && !e.metaKey && !e.ctrlKey && !e.altKey) {
        var t = e.target;
        var typing = t && (t.isContentEditable || /^(INPUT|TEXTAREA|SELECT)$/.test(t.tagName));
        var filter = document.querySelector('[data-tool-filter]');
        if (!typing && filter) {
          e.preventDefault();
          filter.focus();
          filter.select();
        }
      }
    });
  }

  function initCopy() {
    document.addEventListener('click', function (e) {
      var btn = e.target.closest('button');
      if (!btn) return;
      if (btn.dataset.copyTarget) {
        var el = document.querySelector(btn.dataset.copyTarget);
        if (el) copyText(elementText(el), btn);
      } else if (btn.dataset.copyTable) {
        var table = document.querySelector(btn.dataset.copyTable);
        if (table) copyText(tableToTsv(table), btn);
      } else if (btn.dataset.useAsInput) {
        var from = document.querySelector(btn.dataset.useAsInput);
        var to = document.querySelector(btn.dataset.inputTarget);
        if (from && to) {
          to.value = elementText(from);
          to.focus();
          flash(btn, 'Done');
        }
      }
    });
  }

  function initFilter() {
    var input = document.querySelector('[data-tool-filter]');
    if (!input) return;
    var items = Array.prototype.slice.call(document.querySelectorAll('[data-filter-item]'));
    var cats = Array.prototype.slice.call(document.querySelectorAll('[data-filter-cat]'));

    function apply() {
      var q = input.value.trim().toLowerCase();
      items.forEach(function (el) {
        var hit = !q || (el.dataset.filterText || '').toLowerCase().indexOf(q) !== -1;
        el.hidden = !hit;
      });
      cats.forEach(function (cat) {
        var next = cat.nextElementSibling;
        var visible = false;
        if (cat.classList.contains('cat-title')) {
          var cards = next ? next.querySelectorAll('[data-filter-item]:not([hidden])') : [];
          visible = cards.length > 0;
        } else {
          while (next && !next.hasAttribute('data-filter-cat')) {
            if (next.hasAttribute('data-filter-item') && !next.hidden) visible = true;
            next = next.nextElementSibling;
          }
        }
        cat.hidden = !visible;
        if (cat.classList.contains('cat-title') && cat.nextElementSibling) {
          cat.nextElementSibling.hidden = !visible;
        }
      });
      var empty = document.querySelector('[data-filter-empty]');
      if (empty) {
        empty.hidden = !q || items.some(function (el) { return !el.hidden; });
      }
    }

    input.addEventListener('input', apply);
    input.addEventListener('keydown', function (e) {
      if (e.key === 'Enter') {
        var first = items.filter(function (el) {
          return !el.hidden && el.closest('.sidebar');
        })[0];
        if (first) window.location.href = first.href;
      } else if (e.key === 'Escape') {
        input.value = '';
        apply();
        input.blur();
      }
    });
  }

  function formatSize(bytes) {
    if (bytes < 1024) return bytes + ' bytes';
    if (bytes < 1024 * 1024) return (bytes / 1024).toFixed(1) + ' KB';
    return (bytes / (1024 * 1024)).toFixed(1) + ' MB';
  }

  function initDropzones(root) {
    root.querySelectorAll('[data-dropzone]').forEach(function (zone) {
      var input = zone.querySelector('input[type=file]');
      var label = zone.querySelector('[data-file-name]');
      if (!input || !label) return;

      function keepCourseFilesOnly() {
        if (!input.hasAttribute('webkitdirectory') || !input.files || !window.DataTransfer) return;
        var kept = new DataTransfer();
        Array.prototype.forEach.call(input.files, function (f) {
          var path = f.webkitRelativePath || f.name;
          var hidden = path.split('/').some(function (part) { return part.charAt(0) === '.'; });
          if (!hidden && /\.txt$/i.test(f.name)) kept.items.add(f);
        });
        input.files = kept.files;
      }

      function update() {
        var files = Array.prototype.slice.call(input.files || [], 0, input.multiple ? undefined : 1);
        if (files.length === 0) {
          label.textContent = '';
          return;
        }
        var total = files.reduce(function (sum, f) { return sum + f.size; }, 0);
        if (input.hasAttribute('webkitdirectory')) {
          var root = (files[0].webkitRelativePath || '').split('/')[0] || files[0].name;
          label.textContent = root + ' (' + files.length + ' files, ' + formatSize(total) + ')';
          return;
        }
        var names = files.map(function (f) { return f.name; }).join(', ');
        label.textContent = (files.length > 1 ? files.length + ' files: ' : '') + names + ' (' + formatSize(total) + ')';
      }

      zone.addEventListener('click', function (e) {
        if (e.target !== input && !input.disabled) input.click();
      });
      input.addEventListener('change', function () {
        keepCourseFilesOnly();
        update();
      });
      ['dragenter', 'dragover'].forEach(function (name) {
        zone.addEventListener(name, function (e) {
          e.preventDefault();
          zone.classList.add('dragover');
        });
      });
      ['dragleave', 'drop'].forEach(function (name) {
        zone.addEventListener(name, function () {
          zone.classList.remove('dragover');
        });
      });
      zone.addEventListener('drop', function (e) {
        e.preventDefault();
        if (input.hasAttribute('webkitdirectory')) {
          label.textContent = 'Dropping is not supported for folders. Click to choose a folder.';
          return;
        }
        if (e.dataTransfer && e.dataTransfer.files && e.dataTransfer.files.length) {
          input.files = e.dataTransfer.files;
          update();
        }
      });
      update();
    });
  }

  function initRemembered(root) {
    root.querySelectorAll('form[data-tool-id]').forEach(function (form) {
      var key = STORE_PREFIX + form.dataset.toolId;

      function fields() {
        return Array.prototype.filter.call(form.elements, function (el) {
          // hidden inputs include the per-session _csrf token, restoring a stale one makes the POST fail with 403
          return el.name && el.type !== 'file' && el.type !== 'submit' && el.type !== 'button' && el.type !== 'hidden';
        });
      }

      if (form.dataset.fresh === 'true') {
        var saved = readStore(key);
        if (saved) {
          try {
            var data = JSON.parse(saved);
            fields().forEach(function (el) {
              if (!(el.name in data)) return;
              if (el.type === 'checkbox') el.checked = data[el.name] === true;
              else el.value = data[el.name];
            });
          } catch (e) {
            writeStore(key, null);
          }
        }
      }

      form.addEventListener('submit', function () {
        var data = {};
        fields().forEach(function (el) {
          data[el.name] = el.type === 'checkbox' ? el.checked : el.value;
        });
        writeStore(key, JSON.stringify(data));
      });

      var reset = form.querySelector('[data-reset]');
      if (reset) {
        reset.addEventListener('click', function () {
          writeStore(key, null);
        });
      }
    });
  }

  function initDependentOptions(root) {
    root.querySelectorAll('form[data-tool-id]').forEach(function (form) {
      var selects = Array.prototype.slice.call(form.querySelectorAll('select[data-options-by]'));
      if (!selects.length) return;
      var maps = selects.map(function (el) {
        return JSON.parse(el.dataset.optionsMap);
      });

      function apply() {
        // DOM order is provider, model, effort, so a change ripples down the chain in one pass
        selects.forEach(function (select, i) {
          var control = form.elements.namedItem(select.dataset.optionsBy);
          var allowed = control && control.value ? maps[i][control.value] : null;
          Array.prototype.forEach.call(select.options, function (option) {
            var ok = !option.value || !allowed || allowed.indexOf(option.value) >= 0;
            option.hidden = !ok;
            option.disabled = !ok;
          });
          var selected = select.options[select.selectedIndex];
          if (!selected || selected.disabled) {
            var first = Array.prototype.find.call(select.options, function (option) {
              return !option.disabled && option.value;
            });
            var hasBlank = Array.prototype.some.call(select.options, function (option) {
              return !option.value;
            });
            select.value = !hasBlank && first ? first.value : '';
          }
        });
      }

      form.addEventListener('change', apply);
      apply();
    });
  }

  function initVisibility(root) {
    root.querySelectorAll('form[data-tool-id]').forEach(function (form) {
      var dependents = form.querySelectorAll('[data-visible-when]');
      if (!dependents.length) return;

      function apply() {
        dependents.forEach(function (field) {
          var rule = field.dataset.visibleWhen;
          var at = rule.indexOf('=');
          var control = form.elements.namedItem(rule.slice(0, at));
          if (!control) return;
          var current = control.type === 'checkbox' ? String(control.checked) : control.value;
          var visible = current === rule.slice(at + 1);
          field.hidden = !visible;
          // disabled inputs are not submitted, so a hidden field cannot send a stale value or file
          field.querySelectorAll('input, select, textarea').forEach(function (el) {
            el.disabled = !visible;
          });
        });
      }

      form.addEventListener('change', apply);
      apply();
    });
  }

  function initRowLinks() {
    document.addEventListener('click', function (e) {
      if (e.target.closest('a, button')) return;
      var row = e.target.closest('tr[data-href]');
      if (row && !String(window.getSelection())) window.location.href = row.dataset.href;
    });
  }

  function initAfterRender() {
    var invalid = document.querySelector('.has-error input, .has-error select, .has-error textarea');
    if (invalid) {
      var details = invalid.closest('details');
      if (details) details.open = true;
      invalid.focus();
      return;
    }
    var waiting = document.querySelector('.job-awaiting');
    if (waiting) {
      waiting.scrollIntoView({ block: 'nearest' });
      return;
    }
    var target = document.querySelector('#result') || document.querySelector('.alert-error');
    var workspace = document.querySelector('.workspace');
    var sideBySide = workspace &&
      window.getComputedStyle(workspace).gridTemplateColumns.trim().split(/\s+/).length > 1;
    if (target && target.id === 'result' && sideBySide) return;
    if (target && target.scrollIntoView) {
      var reduce = window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;
      target.scrollIntoView({ behavior: reduce ? 'auto' : 'smooth', block: 'start' });
    }
  }

  function initSidebarToggle() {
    var btn = document.querySelector('[data-sidebar-toggle]');
    if (!btn) return;
    var root = document.documentElement;

    function isMobile() {
      return window.matchMedia('(max-width: 760px)').matches;
    }

    function syncExpanded() {
      var expanded = isMobile()
        ? document.body.classList.contains('sidebar-open')
        : !root.classList.contains('sidebar-collapsed');
      btn.setAttribute('aria-expanded', expanded ? 'true' : 'false');
    }

    btn.addEventListener('click', function () {
      if (isMobile()) {
        document.body.classList.toggle('sidebar-open');
      } else {
        var collapsed = root.classList.toggle('sidebar-collapsed');
        writeStore(COLLAPSED_KEY, collapsed ? '1' : '0');
      }
      syncExpanded();
    });
    window.addEventListener('resize', syncExpanded);
    syncExpanded();
  }

  function refreshContent() {
    window.fetch(window.location.href, { credentials: 'same-origin', cache: 'no-store' })
      .then(function (response) {
        if (!response.ok) throw new Error('HTTP ' + response.status);
        return response.text();
      })
      .then(function (html) {
        var page = new DOMParser().parseFromString(html, 'text/html');
        var next = page.querySelector('main.content');
        if (!next) throw new Error('Unexpected page');
        var content = document.importNode(next, true);
        document.querySelector('main.content').replaceWith(content);
        document.title = page.title;
        initContent(content);
        initAfterRender();
      })
      .catch(function () {
        window.location.reload();
      });
  }

  function initJobPolling() {
    var panel = document.querySelector('[data-job-status-url]');
    if (!panel) return;
    var url = panel.dataset.jobStatusUrl;
    var elapsed = panel.querySelector('[data-job-elapsed]');
    var started = Date.now() - Number(panel.dataset.elapsedMs || 0);
    var clock;

    // visible from another tab or window, where the user is while preparing the browsers
    if (panel.dataset.awaiting === 'true') document.title = '● Continue · ' + document.title;

    document.querySelectorAll('form[data-tool-id]').forEach(function (form) {
      form.dataset.running = 'true';
      var button = form.querySelector('[data-run]');
      if (button) button.disabled = true;
    });

    function tick() {
      if (elapsed) elapsed.textContent = Math.floor((Date.now() - started) / 1000) + 's';
    }

    function poll() {
      window.fetch(url, { credentials: 'same-origin', cache: 'no-store' })
        .then(function (response) {
          // 404 means the job expired or the app restarted; reloading shows that message
          if (response.status === 404) return null;
          if (!response.ok) throw new Error('HTTP ' + response.status);
          return response.json();
        })
        .then(function (job) {
          if (!job) {
            window.location.reload();
          } else if (job.status !== 'RUNNING' || String(job.awaiting) !== panel.dataset.awaiting) {
            window.clearInterval(clock);
            refreshContent();
          } else {
            window.setTimeout(poll, 2000);
          }
        })
        .catch(function () {
          window.setTimeout(poll, 2000);
        });
    }

    tick();
    clock = window.setInterval(tick, 1000);
    window.setTimeout(poll, 500);
  }

  function initContent(root) {
    initRunState(root);
    initDropzones(root);
    initRemembered(root);
    initDependentOptions(root);
    initVisibility(root);
    initJobPolling();
  }

  function init() {
    initContent(document);
    initPageShow();
    initShortcuts();
    initCopy();
    initRowLinks();
    initFilter();
    initSidebarToggle();
    initAfterRender();
  }

  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', init);
  else init();
})();
