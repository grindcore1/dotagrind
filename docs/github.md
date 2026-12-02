# Как загрузить DotaGrind на GitHub

## 1. Создай пустой репозиторий

Открой [github.com/new](https://github.com/new) и назови репозиторий `dotagrind-android`. Создай пустой репозиторий, чтобы загрузить готовую историю вместе с README и .gitignore. Если сдача идёт через приватный репозиторий, выдай преподавателю доступ через **Settings → Collaborators**.

## 2. Распакуй комплект и проверь историю

Открой терминал в папке `dotagrind-submission`, появившейся после распаковки архива, и выполни команды.

```bash
cd dotagrind
git status
git log --oneline -12
```

История уже находится в скрытой папке `.git`. Команда `git status` покажет, остались ли изменения для коммита.

## 3. Привяжи GitHub и отправь коммиты

Вставь адрес своего репозитория вместо примера с `USERNAME`. При запросе авторизации используй вход в GitHub через настроенный менеджер учётных данных или GitHub CLI.

```bash
git remote add origin https://github.com/USERNAME/dotagrind-android.git
git remote -v
git push -u origin main
```

Если Git сообщает, что `origin` уже существует, проверь его адрес командой `git remote -v`. Если адрес относится к другому репозиторию, укажи новый через `git remote set-url origin https://github.com/USERNAME/dotagrind-android.git` и повтори отправку. После загрузки обнови страницу на GitHub и проверь, что видны README, папки `app`, `docs` и `site`.

## 4. Сделай свой коммит после правок

После изменения README, кода или лендинга выбери нужные файлы и отправь изменения. Здесь пример с README.

```bash
git status
git diff
git add README.md
git commit -m "docs: update project information"
git push
```

## 5. Приложи APK к сдаче

В репозитории открой **Releases → Draft a new release**, создай тег `v1.2.0` для ветки `main` и прикрепи из комплекта `dotagrind.apk`, `dotagrind-defense.pptx` и `dotagrind-report.html`. Нажми **Publish release**, затем проверь ссылку на загрузку. Для сдачи понадобятся ссылка на репозиторий, APK или релиз, отчёт и презентация.

## 6. Опубликуй лендинг на GitHub Pages

Используй отдельный публичный репозиторий `dotagrind`. Репозиторий приложения `dotagrind-android` и репозиторий лендинга можно вести отдельно.

1. Распакуй комплект `dotagrind-pages.zip`. Если уже распакован полный архив проекта, используй содержимое `dotagrind/site/` из него.
2. Создай публичный репозиторий `dotagrind` на GitHub. Загрузить нужно файлы из комплекта прямо в корень репозитория, включая `.nojekyll`, `index.html`, `home.png`, `match.png` и `dotagrind.apk`. Сохрани их в ветке `main`. Файл `.nojekyll` может быть скрыт в файловом менеджере.
3. Открой **Settings → Pages**. В **Build and deployment** выбери **Deploy from a branch**, затем **main → / (root)** и нажми **Save**.
4. После успешного деплоя открой адрес из **Settings → Pages**. Для репозитория `dotagrind` обычный адрес имеет вид `https://USERNAME.github.io/dotagrind/`. Проверь, что открываются главная страница, оба изображения и кнопка «Скачать APK».

[Документация GitHub Pages](https://docs.github.com/en/pages/getting-started-with-github-pages/configuring-a-publishing-source-for-your-github-pages-site).

[Официальная инструкция по загрузке проекта](https://docs.github.com/en/migrations/importing-source-code/using-the-command-line-to-import-source-code/adding-locally-hosted-code-to-github?platform=linux) · [Инструкция по релизам](https://docs.github.com/en/repositories/releasing-projects-on-github/managing-releases-in-a-repository).
