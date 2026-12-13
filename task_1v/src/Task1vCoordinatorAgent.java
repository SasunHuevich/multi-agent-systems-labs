import jade.core.Agent;
import jade.core.AID;
import jade.core.behaviours.FSMBehaviour;
import jade.core.behaviours.SimpleBehaviour;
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

public class Task1vCoordinatorAgent extends Agent {
    private static final String STATE_WAITING = "waiting";
    private static final String STATE_COMPUTING = "computing";

    private static final int TRANSITION_REQUEST_RECEIVED = 1;
    private static final int TRANSITION_COMPUTATION_FINISHED = 0;

    private Logger logger;
    private FSMBehaviour fsm;

    private List<String> currentCalculators = new ArrayList<>();

    private ACLMessage activeRequest;
    private int activeA;
    private int activeB;
    private String activeConvId;

    private final Map<String, Integer> responses = new HashMap<>();
    private int expectedReplies = 0;
    private long totalSum = 0;
    private boolean failed = false;

    private boolean requestAccepted = false;
    private boolean computationStarted = false;
    private boolean computationFinished = false;

    protected void setup() {
        logger = Logger.getMyLogger(getLocalName());
        logger.log(Logger.INFO, "Координатор " + getLocalName() + " запущен и находится в состоянии ОЖИДАНИЕ запроса.");

        addBehaviour(new TickerBehaviour(this, 5000) {
            protected void onTick() {
                updateCalculatorsList();
            }
        });

        fsm = new MyFSMBehaviour();
        addBehaviour(fsm);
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

    private class MyFSMBehaviour extends FSMBehaviour {
        MyFSMBehaviour() {
            super(Task1vCoordinatorAgent.this);

            registerFirstState(new WaitingBehaviour(), STATE_WAITING);
            registerState(new ComputingBehaviour(), STATE_COMPUTING);

            registerTransition(STATE_WAITING, STATE_COMPUTING, TRANSITION_REQUEST_RECEIVED);
            registerTransition(STATE_COMPUTING, STATE_WAITING, TRANSITION_COMPUTATION_FINISHED);
        }
    }

    private class WaitingBehaviour extends SimpleBehaviour {
        @Override
        public void action() {
            ACLMessage msg = receive();
            if (msg == null) {
                fsm.block(200);
                return;
            }

            if (msg.getPerformative() == ACLMessage.REQUEST && "sum".equals(msg.getLanguage())) {
                handleNewRequest(msg);
            } else {
                logger.log(Logger.WARNING, "Координатор в состоянии ОЖИДАНИЕ проигнорировал сообщение "
                        + ACLMessage.getPerformative(msg.getPerformative())
                        + " от " + msg.getSender().getLocalName());
            }
        }

        @Override
        public boolean done() {
            return requestAccepted;
        }

        @Override
        public int onEnd() {
            return TRANSITION_REQUEST_RECEIVED;
        }
    }

    private class ComputingBehaviour extends SimpleBehaviour {
        @Override
        public void action() {
            if (!computationStarted) {
                computationStarted = true;
                startComputation();
                if (computationFinished) {
                    return;
                }
            }

            ACLMessage msg = receive();
            if (msg != null) {
                if (msg.getPerformative() == ACLMessage.REQUEST) {
                    ACLMessage reply = msg.createReply();
                    reply.setPerformative(ACLMessage.REFUSE);
                    reply.setContent("Координатор занят вычислением");
                    send(reply);
                    logger.log(Logger.WARNING, "Координатор занят: отправлен REFUSE агенту "
                            + msg.getSender().getLocalName()
                            + " (ID: " + msg.getConversationId() + ")");
                } else if (msg.getPerformative() == ACLMessage.CONFIRM
                        || msg.getPerformative() == ACLMessage.FAILURE
                        || msg.getPerformative() == ACLMessage.REFUSE) {
                    handleCalculatorReply(msg);
                } else {
                    logger.log(Logger.WARNING, "Координатор в состоянии ВЫЧИСЛЕНИЕ проигнорировал сообщение "
                            + ACLMessage.getPerformative(msg.getPerformative())
                            + " от " + msg.getSender().getLocalName());
                }
            }

            checkCompletion();

            if (!computationFinished) {
                fsm.block(100);
            }
        }

        @Override
        public boolean done() {
            return computationFinished;
        }

        @Override
        public int onEnd() {
            return TRANSITION_COMPUTATION_FINISHED;
        }
    }

    private void handleNewRequest(ACLMessage msg) {
        String content = msg.getContent();
        logger.log(Logger.INFO, "Получен запрос на сумму: " + content);

        try {
            String[] parts = content.split(",");
            int a = Integer.parseInt(parts[0].trim());
            int b = Integer.parseInt(parts[1].trim());

            if (a > b) {
                sendFailure(msg, "Неверный диапазон: A должно быть не больше B");
                return;
            }

            activeRequest = msg;
            activeA = a;
            activeB = b;
            activeConvId = UUID.randomUUID().toString();

            responses.clear();
            expectedReplies = 0;
            totalSum = 0;
            failed = false;

            requestAccepted = true;
            computationStarted = false;
            computationFinished = false;

            logger.log(Logger.INFO, "Координатор переходит в состояние ВЫЧИСЛЕНИЕ (ID: " + activeConvId + ")");
        } catch (Exception e) {
            logger.log(Logger.WARNING, "Неверный формат запроса: " + content);
            sendFailure(msg, "Неверный формат. Ожидается: A,B");
        }
    }

    private void startComputation() {
        updateCalculatorsList();

        if (activeRequest == null) {
            computationFinished = true;
            return;
        }

        if (currentCalculators.isEmpty()) {
            logger.log(Logger.WARNING, "Нет доступных вычислителей для обработки запроса!");
            sendFailure(activeRequest, "Нет доступных вычислителей");
            finishComputation();
            return;
        }

        String[] calcs = currentCalculators.toArray(new String[0]);
        int totalNumbers = activeB - activeA + 1;
        int numCalcs = calcs.length;
        int baseSize = totalNumbers / numCalcs;
        int remainder = totalNumbers % numCalcs;

        int currentStart = activeA;
        for (int i = 0; i < numCalcs; i++) {
            int chunkSize = baseSize + (i < remainder ? 1 : 0);
            int currentEnd = currentStart + chunkSize - 1;

            if (chunkSize > 0) {
                ACLMessage req = new ACLMessage(ACLMessage.REQUEST);
                req.addReceiver(new AID(calcs[i], AID.ISLOCALNAME));
                req.setLanguage("sum");
                req.setContent(currentStart + "," + currentEnd);
                req.setConversationId(activeConvId);
                send(req);
                logger.log(Logger.INFO, "Запрос " + calcs[i] + ": " + currentStart + "-" + currentEnd + " (ID: " + activeConvId + ")");
                expectedReplies++;
            }
            currentStart = currentEnd + 1;
        }

        if (expectedReplies == 0) {
            sendFailure(activeRequest, "Не удалось распределить вычисление между вычислителями");
            finishComputation();
        }
    }

    private void handleCalculatorReply(ACLMessage msg) {
        String sender = msg.getSender().getLocalName();
        String convId = msg.getConversationId();

        if (activeConvId == null || !activeConvId.equals(convId)) {
            logger.log(Logger.WARNING, "Получен ответ с неизвестным ConversationId: " + convId);
            return;
        }

        if (responses.containsKey(sender)) {
            return;
        }

        if (msg.getPerformative() == ACLMessage.CONFIRM) {
            try {
                int result = Integer.parseInt(msg.getContent());
                taskResponse(sender, result);
                logger.log(Logger.INFO, "Ответ от " + sender + ": " + result + " (ID: " + convId + ")");
            } catch (Exception e) {
                logger.log(Logger.WARNING, "Не удалось разобрать ответ от " + sender + ": " + msg.getContent());
                failed = true;
                taskResponse(sender, 0);
            }
        } else {
            logger.log(Logger.WARNING, "Вычислитель " + sender + " не смог обработать запрос ("
                    + ACLMessage.getPerformative(msg.getPerformative()) + ", ID: " + convId + ")");
            failed = true;
            taskResponse(sender, 0);
        }
    }

    private void taskResponse(String sender, int result) {
        responses.put(sender, result);
        totalSum += result;
    }

    private void checkCompletion() {
        if (expectedReplies > 0 && responses.size() >= expectedReplies) {
            if (failed) {
                logger.log(Logger.WARNING, "Все ответы собраны, но не все вычислители справились (ID: " + activeConvId + ")");
                sendFailure(activeRequest, "Не все вычислители смогли обработать запрос");
            } else {
                logger.log(Logger.INFO, "Все ответы собраны (ID: " + activeConvId + "). Итоговая сумма: " + totalSum);

                ACLMessage reply = activeRequest.createReply();
                reply.setPerformative(ACLMessage.CONFIRM);
                reply.setContent(String.valueOf(totalSum));
                send(reply);
            }
            finishComputation();
        }
    }

    private void finishComputation() {
        activeRequest = null;
        requestAccepted = false;
        computationFinished = true;

        logger.log(Logger.INFO, "Координатор " + getLocalName() + " вернулся в состояние ОЖИДАНИЕ запроса.");
    }

    private void sendFailure(ACLMessage request, String reason) {
        if (request == null) {
            return;
        }
        ACLMessage reply = request.createReply();
        reply.setPerformative(ACLMessage.FAILURE);
        reply.setContent(reason);
        send(reply);
    }
}