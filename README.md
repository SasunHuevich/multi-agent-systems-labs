### Задача 0
1. Создать проект, подключить к нему JADE (https://jade.tilab.com/dl.php?file=JADE-bin-4.6.0.zip)
2. Запустить главный контейнер с GUI (надёжнее всего сделать это в классе Main)
3. Рассмотреть интерфейс утилиты RMA и её возможности
4. Запустить два DummyAgent и попередавать сообщения между ними. Посмотреть, как это отражается в Sniffer.
5. Создать простейшего агента (наследуем класс Agent) с базовым поведением (наследуем класс Behaviour). В поведении добавить экземпляр jade.util.Logger и через него вывести имя агента.
6. Запустить агента через GUI.
7. Добавить и запустить агента через Main.
8. Добавить в поведение чтение входящих сообщений и вывод в логгер коммуникативного акта, отправителя и содержимого.
9. Поотправлять через DummyAgent сообщения и посмотреть реакцию на консоль.

### Как скачать jade и работать с jade

Ресурс указанный в задаче недоступен, я взял jade из maven:

```bash
curl -O https://repo1.maven.org/maven2/de/enflexit/jade/de.enflexit.jade/4.6.0/de.enflexit.jade-4.6.0.jar
```
И переименовать в jade.jar.

Для мака использовал следующее для xhost:
```bash
brew install --cask xquartz
```

### Запуск 


```bash
defaults write org.xquartz.X11 nolisten_tcp -bool false
defaults write org.xquartz.X11 enable_iglx -bool true
open -a XQuartz
```

Потом можно дёргать run.sh