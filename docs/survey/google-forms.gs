/**
 * Создаёт опрос DotaGrind и связанную таблицу ответов в аккаунте,
 * под которым запущен скрипт. Ссылки появятся в журнале выполнения.
 */
function createDotaGrindSurvey() {
  const title = 'Как вы смотрите статистику Dota 2 с телефона?';
  const properties = PropertiesService.getScriptProperties();
  const lock = LockService.getScriptLock();
  lock.waitLock(30000);

  try {
    let formId = properties.getProperty('DOTAGRIND_GOOGLE_FORM_ID');
    let form;
    if (formId) {
      form = FormApp.openById(formId);
    } else {
      form = FormApp.create(title, false);
      formId = form.getId();
      properties.setProperty('DOTAGRIND_GOOGLE_FORM_ID', formId);
    }

    form.setDescription(
      'Короткий учебный опрос DotaGrind для игроков Dota 2. Займёт около трёх минут. ' +
      'Ориентируйтесь на последние 30 дней. В открытом ответе не указывайте имя, ник или контакты. ' +
      'Укажите один ответ в каждом вопросе, кроме вопроса о затруднениях. Последний вопрос по желанию.'
    );
    form.setCollectEmail(false);
    form.setLimitOneResponsePerUser(false);
    form.setPublishingSummary(false);
    form.setShowLinkToRespondAgain(false);
    form.setConfirmationMessage('Спасибо! Ваш ответ сохранён.');

    const sectionNames = {
      Q01: 'Ваш опыт в Dota 2',
      Q03: 'Последний поиск с телефона',
      Q09: 'Подготовка к следующей игре'
    };
    const existing = new Set(form.getItems().map(item => item.getTitle()));
    getDotaGrindQuestions().forEach(question => {
      const section = sectionNames[question.id];
      if (section && !existing.has(section)) {
        form.addSectionHeaderItem().setTitle(section);
      }
      const label = question.id + ' ' + question.name;
      if (existing.has(label)) return;

      if (question.type === 'open') {
        form.addParagraphTextItem()
          .setTitle(label)
          .setHelpText('По желанию. Не добавляйте личные данные.')
          .setRequired(false);
        return;
      }

      if (question.type === 'multi') {
        form.addCheckboxItem()
          .setTitle(label)
          .setHelpText('Если вы не искали или затруднений не было, выберите только соответствующий вариант.')
          .setChoiceValues(question.options)
          .setRequired(true);
      } else {
        form.addMultipleChoiceItem()
          .setTitle(label)
          .setChoiceValues(question.options)
          .setRequired(true);
      }
    });

    let spreadsheetId = form.getDestinationId() || properties.getProperty('DOTAGRIND_GOOGLE_RESPONSES_ID');
    if (!spreadsheetId) {
      spreadsheetId = SpreadsheetApp.create('Анкетирование DotaGrind — ответы').getId();
      properties.setProperty('DOTAGRIND_GOOGLE_RESPONSES_ID', spreadsheetId);
    }
    if (form.getDestinationId() !== spreadsheetId) {
      form.setDestination(FormApp.DestinationType.SPREADSHEET, spreadsheetId);
    }

    if (!form.isPublished()) form.setPublished(true);
    if (!form.isAcceptingResponses()) form.setAcceptingResponses(true);

    const urls = {
      publicForm: form.getPublishedUrl(),
      edit: form.getEditUrl(),
      responses: SpreadsheetApp.openById(spreadsheetId).getUrl()
    };
    console.log('Ссылка для респондентов: ' + urls.publicForm);
    console.log('Редактирование формы: ' + urls.edit);
    console.log('Таблица ответов: ' + urls.responses);
    return urls;
  } finally {
    lock.releaseLock();
  }
}

function getDotaGrindQuestions() {
  return [
  {"id":"Q01","name":"Как часто вы играли в Dota 2 за последние 30 дней?","type":"single","options":["4–7 дней в неделю","1–3 дня в неделю","Реже раза в неделю","Не играл(а)"]},
  {"id":"Q02","name":"Сколько раз за последние 30 дней вы искали статистику Dota 2 с телефона?","type":"single","options":["Ни разу","Один раз","2–3 раза","4 раза и более"]},
  {"id":"Q03","name":"Что вы искали в последний раз с телефона?","type":"single","options":["Разбор конкретного матча","Статистику игрока","Статистику или сборку героя","Другое","Не искал(а) с телефона"]},
  {"id":"Q04","name":"Чем вы воспользовались в тот последний раз?","type":"single","options":["Сайтом в браузере (например OpenDota)","Мобильным приложением","Чатом или помощью знакомых","Другим способом","Не искал(а) с телефона"]},
  {"id":"Q05","name":"Чем закончился последний поиск статистики с телефона?","type":"single","options":["Нашёл(ла) нужное сразу","Нашёл(ла) после дополнительных переходов или поисков","Отложил(а) до компьютера","Прекратил(а) поиск и не возвращался(лась)","Не искал(а) с телефона"]},
  {"id":"Q06","name":"Сколько раз за месяц вы откладывали разбор до компьютера или бросали его?","type":"single","options":["Ни разу","Один раз","2–3 раза","4 раза и более","Не искал(а) с телефона"]},
  {"id":"Q07","name":"Что затруднило последний поиск? Можно выбрать несколько вариантов.","type":"multi","options":["Мелкие таблицы на экране","Много переходов","Трудно найти матч или игрока","Трудно найти предметы и способности","Не хватало данных о матче","Неудобно сравнивать игроков","Другое","Затруднений не было","Не искал(а) с телефона"]},
  {"id":"Q08","name":"Сколько примерно занял последний поиск статистики с телефона?","type":"single","options":["Меньше минуты","1–3 минуты","4–10 минут","Больше 10 минут","Не завершил(а) поиск","Не искал(а) с телефона"]},
  {"id":"Q09","name":"Как часто вы проверяли статистику героя перед рейтинговой игрой за последние 30 дней?","type":"single","options":["Ни разу","Один раз","2–3 раза","4 раза и более","Не играл(а) в рейтинге"]},
  {"id":"Q10","name":"Что вы бы открыли в первую очередь в мобильном приложении для статистики Dota 2?","type":"single","options":["Ход матча и графики","Предметы и прокачку участника","Общий винрейт и историю игрока","Винрейт и пикрейт героев по рангам","Сохранённый офлайн-разбор","Ничего из перечисленного"]},
  {"id":"Q11","name":"Попробовали бы вы разбор публичного матча по ID в Android-приложении?","type":"single","options":["Точно не попробую","Скорее не попробую","Пока не знаю","Скорее попробую","Точно попробую","Не пользуюсь Android"]},
  {"id":"Q12","name":"Вспомните конкретный поиск с телефона. Что помогло или что помешало?","type":"open"}
];
}
