import jade.core.Agent;
import jade.core.AID;
import jade.core.behaviours.CyclicBehaviour;
import jade.core.behaviours.TickerBehaviour;
import jade.domain.DFService;
import jade.domain.FIPAAgentManagement.DFAgentDescription;
import jade.domain.FIPAAgentManagement.ServiceDescription;
import jade.domain.FIPAException;
import jade.lang.acl.ACLMessage;
import jade.util.Logger;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class Task1bCoordinatorAgent extends Agent {
    private Logger logger;
    
    private List<String> currentCalculators = new ArrayList<>();

    protected void setup() {
        logger = Logger.getMyLogger(getLocalName());
        logger.log(Logger.INFO, "Координатор " + getLocalName() + " запущен.");

        addBehaviour(new TickerBehaviour(this, 5000) {
            protected void onTick() {
                updateCalculatorsList();
            }
        });

        addBehaviour(new MyBehaviour());
    }

    private void updateCalculatorsList() {
        DFAgentDescription template = new DFAgentDescription();
        ServiceDescription sd = new ServiceDescription();
        sd.setType("sum-calculator");
        template.addServices(sd);

        try {
            DFAgentDescription[] result = DFService.search(this, template);
            List<String> newList = new ArrayList<>();
            for (DFAgentDescription dfd : result) {
                newList.add(dfd.getName().getLocalName());
            }
            
            if (!newList.equals(currentCalculators)) {
                currentCalculators = newList;
                logger.log(Logger.WARNING, "Список вычислителей обновлен. Найдено: " + currentCalculators.size() + " -> " + currentCalculators);
            }
        } catch (FIPAException e) {
            logger.log(Logger.WARNING, "Ошибка поиска в DF: " + e.getMessage());
        }
    }

    private class MyBehaviour extends CyclicBehaviour {
        private Map<String, Task> activeTasks = new HashMap<>();

        @Override
        public void action() {
            ACLMessage msg = receive();
            if (msg != null) {
                if (msg.getPerformative() == ACLMessage.REQUEST && "sum".equals(msg.getLanguage())) {
                    handleNewRequest(msg);
                } else if (msg.getPerformative() == ACLMessage.CONFIRM || msg.getPerformative() == ACLMessage.FAILURE) {
                    handleCalculatorReply(msg);
                }
            }

            checkCompletedTasks();

            if (msg == null && activeTasks.isEmpty()) {
                block();
            }
        }

        private void handleNewRequest(ACLMessage msg) {
            String content = msg.getContent();
            logger.log(Logger.INFO, "Получен запрос на сумму: " + content);

            // Было бы неплохо еще сюда обновление списка вставить
            
            if (currentCalculators.isEmpty()) {
                logger.log(Logger.WARNING, "Нет доступных вычислителей для обработки запроса!");
                ACLMessage reply = msg.createReply();
                reply.setPerformative(ACLMessage.FAILURE);
                reply.setContent("Нет доступных вычислителей");
                send(reply);
                return;
            }

            try {
                String[] parts = content.split(",");
                int a = Integer.parseInt(parts[0].trim());
                int b = Integer.parseInt(parts[1].trim());

                String convId = UUID.randomUUID().toString();
                
                String[] calcs = currentCalculators.toArray(new String[0]);
                Task task = new Task(convId, msg, a, b, calcs);
                activeTasks.put(convId, task);

                int totalNumbers = b - a + 1;
                int numCalcs = task.calculators.length;
                int baseSize = totalNumbers / numCalcs;
                int remainder = totalNumbers % numCalcs;

                int currentStart = a;
                for (int i = 0; i < numCalcs; i++) {
                    int chunkSize = baseSize + (i < remainder ? 1 : 0);
                    int currentEnd = currentStart + chunkSize - 1;

                    if (chunkSize > 0) {
                        ACLMessage req = new ACLMessage(ACLMessage.REQUEST);
                        req.addReceiver(new AID(task.calculators[i], AID.ISLOCALNAME));
                        req.setLanguage("sum");
                        req.setContent(currentStart + "," + currentEnd);
                        req.setConversationId(convId);
                        send(req);
                        logger.log(Logger.INFO, "Запрос " + task.calculators[i] + ": " + currentStart + "-" + currentEnd + " (ID: " + convId + ")");
                        task.expectedReplies++;
                    }
                    currentStart = currentEnd + 1;
                }

            } catch (Exception e) {
                logger.log(Logger.WARNING, "Неверный формат запроса: " + content);
                ACLMessage reply = msg.createReply();
                reply.setPerformative(ACLMessage.FAILURE);
                reply.setContent("Неверный формат. Ожидается: A,B");
                send(reply);
            }
        }

        private void handleCalculatorReply(ACLMessage msg) {
            String sender = msg.getSender().getLocalName();
            String convId = msg.getConversationId();

            Task task = activeTasks.get(convId);
            if (task == null) {
                logger.log(Logger.WARNING, "Получен ответ с неизвестным ConversationId: " + convId);
                return;
            }

            if (msg.getPerformative() == ACLMessage.CONFIRM) {
                int result = Integer.parseInt(msg.getContent());
                task.responses.put(sender, result);
                task.totalSum += result;
                logger.log(Logger.INFO, "Ответ от " + sender + ": " + result + " (ID: " + convId + ")");
            } else {
                logger.log(Logger.WARNING, "Ошибка от " + sender + " (ID: " + convId + ")");
                task.responses.put(sender, 0);
            }
        }

        private void checkCompletedTasks() {
            String completedConvId = null;
            for (Map.Entry<String, Task> entry : activeTasks.entrySet()) {
                Task task = entry.getValue();
                if (task.responses.size() >= task.expectedReplies && task.expectedReplies > 0) {
                    logger.log(Logger.INFO, "Все ответы собраны (ID: " + task.convId + "). Итоговая сумма: " + task.totalSum);
                    
                    ACLMessage reply = task.originalRequest.createReply();
                    reply.setPerformative(ACLMessage.CONFIRM);
                    reply.setContent(String.valueOf(task.totalSum));
                    send(reply);
                    
                    completedConvId = entry.getKey();
                    break;
                }
            }
            if (completedConvId != null) {
                activeTasks.remove(completedConvId);
            }
        }

        private class Task {
            String convId;
            ACLMessage originalRequest;
            int a, b;
            String[] calculators;
            Map<String, Integer> responses = new HashMap<>();
            int expectedReplies = 0;
            long totalSum = 0;

            Task(String convId, ACLMessage request, int a, int b, String[] calculators) {
                this.convId = convId;
                this.originalRequest = request;
                this.a = a;
                this.b = b;
                this.calculators = calculators;
            }
        }
    }
}