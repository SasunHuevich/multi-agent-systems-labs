# Задача 1d

Реализовать взаимодействие «заказчика» и «координаторов» через ContractNet.

## Отчёт

Теперь координаторы работают через тендерную систему. Логика калькуляторов не менялась.

Через фронтенд отправил запрос к координаторам. После этого второму координатору отправил ACCEPT_PROPOSAL, первому — REJECT_PROPOSAL.

В сниффере много шума из-за обращения к DF, поэтому пришлось длинный скрин прикладывать:

![Сниффер](img/sniffer_tender.png)

На reject агент не отвечал, на accept прислал сумму, как и ожидалось:

![Запросы](img/requests.png)

В логах видно, что оба запроса были корректно обработаны:

```
INFO: Координатор coordinator1 получил CFP на сумму: 1,100 от da0 (ID: task-1d)
Dec 13, 2026 3:12:42 PM Task1dCoordinatorAgent handleCfp
INFO: Координатор coordinator2 получил CFP на сумму: 1,100 от da0 (ID: task-1d)
Dec 13, 2026 3:12:42 PM Task1dCoordinatorAgent handleCfp
INFO: Координатор coordinator2 отправил PROPOSE на 1,100 (ID: task-1d)
Dec 13, 2026 3:12:42 PM Task1dCoordinatorAgent handleCfp
INFO: Координатор coordinator1 отправил PROPOSE на 1,100 (ID: task-1d)
Dec 13, 2026 3:12:56 PM Task1dCoordinatorAgent handleAcceptProposal
INFO: Координатор coordinator2 получил ACCEPT_PROPOSAL от da0 (ID: task-1d)
Dec 13, 2026 3:12:56 PM Task1dCoordinatorAgent handleAcceptProposal
INFO: Координатор coordinator2 переходит в состояние ВЫЧИСЛЕНИЕ (ID: task-1d)
Dec 13, 2026 3:12:56 PM Task1dCoordinatorAgent startComputation
INFO: Координатор coordinator2: запрос calc3 1-34 (ID: task-1d)
Dec 13, 2026 3:12:56 PM Task1dCalculatorAgent$MyBehaviour action
INFO: Принял запрос 1-34 от coordinator2 (ID: task-1d). Запускаю вычисление в отдельном потоке.
Dec 13, 2026 3:12:56 PM Task1dCoordinatorAgent startComputation
INFO: Координатор coordinator2: запрос calc1 35-67 (ID: task-1d)
Dec 13, 2026 3:12:56 PM Task1dCoordinatorAgent startComputation
INFO: Координатор coordinator2: запрос calc2 68-100 (ID: task-1d)
Dec 13, 2026 3:12:56 PM Task1dCalculatorAgent$MyBehaviour action
INFO: Принял запрос 35-67 от coordinator2 (ID: task-1d). Запускаю вычисление в отдельном потоке.
Dec 13, 2026 3:12:56 PM Task1dCalculatorAgent$MyBehaviour action
INFO: Принял запрос 68-100 от coordinator2 (ID: task-1d). Запускаю вычисление в отдельном потоке.
Dec 13, 2026 3:12:56 PM Task1dCalculatorAgent$ComputeBehaviour action
INFO: [calc3#ComputeBehaviour] Начал вычисление 1-34 для coordinator2 (ID: task-1d)
Dec 13, 2026 3:12:56 PM Task1dCalculatorAgent$ComputeBehaviour action
INFO: [calc2#ComputeBehaviour] Начал вычисление 68-100 для coordinator2 (ID: task-1d)
Dec 13, 2026 3:12:56 PM Task1dCalculatorAgent$ComputeBehaviour action
INFO: [calc1#ComputeBehaviour] Начал вычисление 35-67 для coordinator2 (ID: task-1d)
Dec 13, 2026 3:12:59 PM Task1dCalculatorAgent$ComputeBehaviour action
INFO: [calc2#ComputeBehaviour] Завершил вычисление 68-100 = 2772 за 3006 мс (ID: task-1d)
Dec 13, 2026 3:12:59 PM Task1dCalculatorAgent$ComputeBehaviour action
INFO: [calc1#ComputeBehaviour] Завершил вычисление 35-67 = 1683 за 3007 мс (ID: task-1d)
Dec 13, 2026 3:12:59 PM Task1dCalculatorAgent$ComputeBehaviour action
INFO: [calc3#ComputeBehaviour] Завершил вычисление 1-34 = 595 за 3007 мс (ID: task-1d)
Dec 13, 2026 3:12:59 PM Task1dCoordinatorAgent handleCalculatorReply
INFO: Координатор coordinator2: ответ от calc2 = 2772 (ID: task-1d)
Dec 13, 2026 3:12:59 PM Task1dCoordinatorAgent handleCalculatorReply
INFO: Координатор coordinator2: ответ от calc3 = 595 (ID: task-1d)
Dec 13, 2026 3:12:59 PM Task1dCoordinatorAgent handleCalculatorReply
INFO: Координатор coordinator2: ответ от calc1 = 1683 (ID: task-1d)
Dec 13, 2026 3:12:59 PM Task1dCoordinatorAgent checkCompletion
INFO: Все ответы собраны (ID: task-1d). Итоговая сумма: 5050
Dec 13, 2026 3:12:59 PM Task1dCoordinatorAgent finishComputation
INFO: Координатор coordinator2 вернулся в состояние ОЖИДАНИЕ CFP.
Dec 13, 2026 3:13:11 PM Task1dCoordinatorAgent handleRejectProposal
INFO: Координатор coordinator1 получил REJECT_PROPOSAL, предложение снято (ID: task-1d)
```