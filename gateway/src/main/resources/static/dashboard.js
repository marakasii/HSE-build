const uploadForm = document.querySelector('#upload-form');
const lookupForm = document.querySelector('#lookup-form');
const lookupAssignment = document.querySelector('#lookup-assignment');
const uploadAssignment = document.querySelector('#upload-assignment');
const uploadMessage = document.querySelector('#upload-message');
const reportMessage = document.querySelector('#report-message');
const summary = document.querySelector('#summary');
const reportList = document.querySelector('#report-list');
const reportTemplate = document.querySelector('#report-template');
const dateFormat = new Intl.DateTimeFormat('ru-RU', { dateStyle: 'medium', timeStyle: 'medium' });
const statusLabels = { PASSED: 'Прошла', FAILED: 'Не прошла', PENDING: 'Ожидает' };
let reportRequest;

async function request(path, options) {
  const response = await fetch(path, options);
  if (!response.ok) {
    const error = await response.json().catch(() => ({}));
    throw Object.assign(new Error(error.message || `Ошибка HTTP ${response.status}.`), {
      submissionId: error.submissionId
    });
  }
  return response.json();
}

function notice(element, message, kind = 'info') {
  element.textContent = message;
  element.dataset.kind = kind;
  element.hidden = !message;
}

function submissionUrl(id, resource) {
  return `/submissions/${encodeURIComponent(id)}/${resource}`;
}

function makeReport(report, expandedId) {
  const { submission, status, analyzedAt, log } = report;
  const card = reportTemplate.content.firstElementChild.cloneNode(true);
  card.open = submission.id === expandedId;
  card.querySelector('.student').textContent = submission.student;
  card.querySelector('.filename').textContent = submission.filename;
  const badge = card.querySelector('.badge');
  badge.dataset.status = status;
  badge.textContent = statusLabels[status];
  card.querySelector('.submission-id').textContent = submission.id;
  card.querySelector('.submitted-at').textContent = dateFormat.format(new Date(submission.submittedAt));
  card.querySelector('.analyzed-at').textContent = analyzedAt ? dateFormat.format(new Date(analyzedAt)) : 'Ожидает анализа';
  card.querySelector('.artifact-link').href = submissionUrl(submission.id, 'artifact');
  for (const line of log.length ? log : ['Лог появится после завершения анализа.']) {
    const item = document.createElement('li');
    item.textContent = line;
    card.querySelector('.log').append(item);
  }

  if (status === 'PENDING') {
    const retry = card.querySelector('.retry');
    retry.hidden = false;
    retry.addEventListener('click', async () => {
      retry.disabled = true;
      const message = card.querySelector('.retry-message');
      notice(message, 'Сдача проверяется…');
      try {
        await request(submissionUrl(submission.id, 'analysis'), { method: 'POST' });
        if (card.isConnected) await loadReports(submission.assignmentId, submission.id);
      } catch (error) {
        notice(message, error.message, 'error');
      } finally {
        retry.disabled = false;
      }
    });
  }
  return card;
}

async function loadReports(assignmentId, expandedId) {
  reportRequest?.abort();
  const controller = new AbortController();
  reportRequest = controller;
  summary.hidden = true;
  reportList.replaceChildren();
  notice(reportMessage, 'Загружаем отчёты…');
  try {
    const data = await request(`/assignments/${encodeURIComponent(assignmentId)}/reports`, {
      signal: controller.signal
    });
    if (controller.signal.aborted) return;
    if (document.activeElement !== lookupAssignment) lookupAssignment.value = assignmentId;
    for (const key of ['total', 'passed', 'failed', 'pending']) {
      document.getElementById(key).textContent = data.summary[key];
    }
    summary.hidden = false;
    reportList.replaceChildren(...data.reports.map(report => makeReport(report, expandedId)));
    notice(reportMessage, data.reports.length ? '' : 'По этому заданию пока нет сдач.');
  } catch (error) {
    if (!controller.signal.aborted) notice(reportMessage, error.message, 'error');
  }
}

lookupForm.addEventListener('submit', event => {
  event.preventDefault();
  loadReports(lookupAssignment.value.trim());
});

uploadForm.addEventListener('submit', async event => {
  event.preventDefault();
  const button = uploadForm.querySelector('button');
  const data = new FormData(uploadForm);
  const assignmentId = uploadAssignment.value.trim();
  data.set('assignmentId', assignmentId);
  button.disabled = true;
  notice(uploadMessage, 'Файл отправлен на проверку…');
  try {
    const report = await request('/submissions', { method: 'POST', body: data });
    notice(uploadMessage, report.successful ? 'Сдача сохранилась и прошла проверку.' : 'Сдача сохранилась. Детали проверки в отчёте.');
    uploadForm.querySelector('input[type=file]').value = '';
    lookupAssignment.value = assignmentId;
    await loadReports(assignmentId, report.submission.id);
  } catch (error) {
    notice(uploadMessage, error.message, 'error');
    if (error.submissionId) {
      const artifact = document.createElement('a');
      artifact.href = submissionUrl(error.submissionId, 'artifact');
      artifact.textContent = 'Скачать сохранённый файл';
      uploadMessage.append(document.createElement('br'), artifact);
      lookupAssignment.value = assignmentId;
      await loadReports(assignmentId, error.submissionId);
    }
  } finally {
    button.disabled = false;
  }
});

loadReports(lookupAssignment.value);
