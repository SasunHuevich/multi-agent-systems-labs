# Задача 1g

Вычисление реализуется «одноразовым» поведением, запущенным в отдельном потоке (попробуйте в параллельном!), который также отсылает ответ координатору. 
Проверьте, что после этой доработки вычислитель сможет работать сразу с несколькими координаторами. Это явно придётся сделать автоматически (в идеале, агентом третьего вида – «заказчиком»)

## Отчёт

Теперь вычислители запускают отдельный поток с одноразовым поведением. Теперь есть класс заказчик, который каждые 10 секунд одновременно отправляет два запроса двум разным координаторам.

![Два запроса одновременно](img/sniffer.png)

По логам видно, что запросы были приняты одновременно:

```
INFO: Раунд 1: заказчик отправил два запроса двум разным координаторам одновременно.
Dec 13, 2026 2:29:46 PM Task1gCoordinatorAgent handleNewRequest
INFO: Координатор переходит в состояние ВЫЧИСЛЕНИЕ (ID: 1008d83d-020d-4760-87dc-70a8c178d4bb)
Dec 13, 2026 2:29:46 PM Task1gCoordinatorAgent handleNewRequest
INFO: Координатор переходит в состояние ВЫЧИСЛЕНИЕ (ID: 1ce22220-4a5f-4f6c-886d-ed021a35c0df)
Dec 13, 2026 2:29:46 PM Task1gCoordinatorAgent startComputation
INFO: Запрос calc3: 101-134 (ID: 1008d83d-020d-4760-87dc-70a8c178d4bb)
Dec 13, 2026 2:29:46 PM Task1gCalculatorAgent$MyBehaviour action
INFO: Принял запрос 101-134 от coordinator2 (ID: 1008d83d-020d-4760-87dc-70a8c178d4bb). Запускаю вычисление в отдельном потоке.
Dec 13, 2026 2:29:46 PM Task1gCoordinatorAgent startComputation
INFO: Запрос calc3: 1-34 (ID: 1ce22220-4a5f-4f6c-886d-ed021a35c0df)
Dec 13, 2026 2:29:46 PM Task1gCalculatorAgent$MyBehaviour action
INFO: Принял запрос 135-167 от coordinator2 (ID: 1008d83d-020d-4760-87dc-70a8c178d4bb). Запускаю вычисление в отдельном потоке.
Dec 13, 2026 2:29:46 PM Task1gCoordinatorAgent startComputation
INFO: Запрос calc1: 135-167 (ID: 1008d83d-020d-4760-87dc-70a8c178d4bb)
Dec 13, 2026 2:29:46 PM Task1gCoordinatorAgent startComputation
INFO: Запрос calc1: 35-67 (ID: 1ce22220-4a5f-4f6c-886d-ed021a35c0df)
Dec 13, 2026 2:29:46 PM Task1gCoordinatorAgent startComputation
INFO: Запрос calc2: 168-200 (ID: 1008d83d-020d-4760-87dc-70a8c178d4bb)
Dec 13, 2026 2:29:46 PM Task1gCoordinatorAgent startComputation
INFO: Запрос calc2: 68-100 (ID: 1ce22220-4a5f-4f6c-886d-ed021a35c0df)
Dec 13, 2026 2:29:46 PM Task1gCalculatorAgent$MyBehaviour action
INFO: Принял запрос 168-200 от coordinator2 (ID: 1008d83d-020d-4760-87dc-70a8c178d4bb). Запускаю вычисление в отдельном потоке.
Dec 13, 2026 2:29:46 PM Task1gCalculatorAgent$MyBehaviour action
INFO: Принял запрос 35-67 от coordinator1 (ID: 1ce22220-4a5f-4f6c-886d-ed021a35c0df). Запускаю вычисление в отдельном потоке.
Dec 13, 2026 2:29:46 PM Task1gCalculatorAgent$MyBehaviour action
INFO: Принял запрос 1-34 от coordinator1 (ID: 1ce22220-4a5f-4f6c-886d-ed021a35c0df). Запускаю вычисление в отдельном потоке.
Dec 13, 2026 2:29:46 PM Task1gCalculatorAgent$MyBehaviour action
INFO: Принял запрос 68-100 от coordinator1 (ID: 1ce22220-4a5f-4f6c-886d-ed021a35c0df). Запускаю вычисление в отдельном потоке.
Dec 13, 2026 2:29:46 PM Task1gCalculatorAgent$ComputeBehaviour action
INFO: [calc1#ComputeBehaviour] Начал вычисление 135-167 для coordinator2 (ID: 1008d83d-020d-4760-87dc-70a8c178d4bb)
Dec 13, 2026 2:29:46 PM Task1gCalculatorAgent$ComputeBehaviour action
INFO: [calc3#ComputeBehaviour] Начал вычисление 1-34 для coordinator1 (ID: 1ce22220-4a5f-4f6c-886d-ed021a35c0df)
Dec 13, 2026 2:29:46 PM Task1gCalculatorAgent$ComputeBehaviour action
INFO: [calc1#ComputeBehaviour] Начал вычисление 35-67 для coordinator1 (ID: 1ce22220-4a5f-4f6c-886d-ed021a35c0df)
Dec 13, 2026 2:29:46 PM Task1gCalculatorAgent$ComputeBehaviour action
INFO: [calc2#ComputeBehaviour] Начал вычисление 168-200 для coordinator2 (ID: 1008d83d-020d-4760-87dc-70a8c178d4bb)
Dec 13, 2026 2:29:46 PM Task1gCalculatorAgent$ComputeBehaviour action
INFO: [calc3#ComputeBehaviour] Начал вычисление 101-134 для coordinator2 (ID: 1008d83d-020d-4760-87dc-70a8c178d4bb)
Dec 13, 2026 2:29:46 PM Task1gCalculatorAgent$ComputeBehaviour action
INFO: [calc2#ComputeBehaviour] Начал вычисление 68-100 для coordinator1 (ID: 1ce22220-4a5f-4f6c-886d-ed021a35c0df)
Dec 13, 2026 2:29:49 PM Task1gCoordinatorAgent handleCalculatorReply
INFO: Ответ от calc1: 1683 (ID: 1ce22220-4a5f-4f6c-886d-ed021a35c0df)
Dec 13, 2026 2:29:49 PM Task1gCalculatorAgent$ComputeBehaviour action
INFO: [calc2#ComputeBehaviour] Завершил вычисление 68-100 = 2772 за 3011 мс (ID: 1ce22220-4a5f-4f6c-886d-ed021a35c0df)
Dec 13, 2026 2:29:49 PM Task1gCalculatorAgent$ComputeBehaviour action
INFO: [calc3#ComputeBehaviour] Завершил вычисление 101-134 = 3995 за 3011 мс (ID: 1008d83d-020d-4760-87dc-70a8c178d4bb)
Dec 13, 2026 2:29:49 PM Task1gCalculatorAgent$ComputeBehaviour action
INFO: [calc2#ComputeBehaviour] Завершил вычисление 168-200 = 6072 за 3010 мс (ID: 1008d83d-020d-4760-87dc-70a8c178d4bb)
Dec 13, 2026 2:29:49 PM Task1gCalculatorAgent$ComputeBehaviour action
INFO: [calc1#ComputeBehaviour] Завершил вычисление 35-67 = 1683 за 3011 мс (ID: 1ce22220-4a5f-4f6c-886d-ed021a35c0df)
Dec 13, 2026 2:29:49 PM Task1gCoordinatorAgent handleCalculatorReply
INFO: Ответ от calc2: 6072 (ID: 1008d83d-020d-4760-87dc-70a8c178d4bb)
Dec 13, 2026 2:29:49 PM Task1gCalculatorAgent$ComputeBehaviour action
INFO: [calc1#ComputeBehaviour] Завершил вычисление 135-167 = 4983 за 3012 мс (ID: 1008d83d-020d-4760-87dc-70a8c178d4bb)
Dec 13, 2026 2:29:49 PM Task1gCalculatorAgent$ComputeBehaviour action
INFO: [calc3#ComputeBehaviour] Завершил вычисление 1-34 = 595 за 3010 мс (ID: 1ce22220-4a5f-4f6c-886d-ed021a35c0df)
Dec 13, 2026 2:29:49 PM Task1gCoordinatorAgent handleCalculatorReply
INFO: Ответ от calc3: 3995 (ID: 1008d83d-020d-4760-87dc-70a8c178d4bb)
Dec 13, 2026 2:29:49 PM Task1gCoordinatorAgent handleCalculatorReply
INFO: Ответ от calc3: 595 (ID: 1ce22220-4a5f-4f6c-886d-ed021a35c0df)
Dec 13, 2026 2:29:50 PM Task1gCoordinatorAgent handleCalculatorReply
INFO: Ответ от calc1: 4983 (ID: 1008d83d-020d-4760-87dc-70a8c178d4bb)
Dec 13, 2026 2:29:50 PM Task1gCoordinatorAgent handleCalculatorReply
INFO: Ответ от calc2: 2772 (ID: 1ce22220-4a5f-4f6c-886d-ed021a35c0df)
Dec 13, 2026 2:29:50 PM Task1gCoordinatorAgent checkCompletion
INFO: Все ответы собраны (ID: 1ce22220-4a5f-4f6c-886d-ed021a35c0df). Итоговая сумма: 5050
Dec 13, 2026 2:29:50 PM Task1gCoordinatorAgent checkCompletion
INFO: Все ответы собраны (ID: 1008d83d-020d-4760-87dc-70a8c178d4bb). Итоговая сумма: 15050
Dec 13, 2026 2:29:50 PM Task1gCoordinatorAgent finishComputation
INFO: Координатор coordinator1 вернулся в состояние ОЖИДАНИЕ запроса.
Dec 13, 2026 2:29:50 PM Task1gCoordinatorAgent finishComputation
INFO: Координатор coordinator2 вернулся в состояние ОЖИДАНИЕ запроса.
Dec 13, 2026 2:29:50 PM Task1gCustomerAgent$MyBehaviour action
INFO: Заказчик получил CONFIRM от coordinator1 (ID: customer-1-100-1): 5050
Dec 13, 2026 2:29:50 PM Task1gCustomerAgent$MyBehaviour action
INFO: Запрос customer-1-100-1 выполнен за 3151 мс. Получено: 5050, ожидалось: 5050 (OK)
Dec 13, 2026 2:29:50 PM Task1gCustomerAgent$MyBehaviour action
INFO: Заказчик получил CONFIRM от coordinator2 (ID: customer-101-200-1): 15050
Dec 13, 2026 2:29:50 PM Task1gCustomerAgent$MyBehaviour action
INFO: Запрос customer-101-200-1 выполнен за 3154 мс. Получено: 15050, ожидалось: 15050 (OK)
Dec 13, 2026 2:29:50 PM Task1gCustomerAgent$MyBehaviour action
INFO: Раунд 1 завершен. Если каждый запрос занял около 3 секунд, вычислители обрабатывали их параллельно.

```