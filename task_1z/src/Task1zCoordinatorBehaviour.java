import jade.core.AID;
import jade.core.Agent;
import jade.core.behaviours.FSMBehaviour;
import jade.core.behaviours.SimpleBehaviour;
import jade.domain.DFService;
import jade.domain.FIPAAgentManagement.DFAgentDescription;
import jade.domain.FIPAAgentManagement.ServiceDescription;
import jade.domain.FIPAException;
import jade.domain.FIPANames;
import jade.lang.acl.ACLMessage;
import jade.util.Logger;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class Task1zCoordinatorBehaviour extends FSMBehaviour {
    private static final String STATE_WAITING = "waiting";
    private static final String STATE_COMPUTING = "computing";

    private static final int TRANSITION_PROPOSAL_ACCEPTED = 1;
    private static final int TRANSITION_COMPUTATION_FINISHED = 0;

    private final Logger logger;

    private List<String> currentCalculators = new ArrayList<>();

    private ACLMessage pendingCfp;
    private int pendingA;
    private int pendingB;
    private String pendingConvId;
    private boolean hasPendingProposal = false;

    private ACLMessage activeRequest;
    private int activeA;
    private int activeB;
    private String activeConvId;

    private final Map<String, Integer> responses = new HashMap<>();
    private int expectedReplies = 0;
    private long totalSum = 0;
    private boolean failed = false;

    private boolean proposalAccepted = false;
    private boolean computationStarted = false;
    private boolean computationFinished = false;

    public Task1zCoordinatorBehaviour(Agent agent) {
        super(agent);
        logger = Logger.getMyLogger(agent.getLocalName());

        registerFirstState(new WaitingBehaviour(), STATE_WAITING);
        registerState(new ComputingBehaviour(), STATE_COMPUTING);

        registerTransition(STATE_WAITING, STATE_COMPUTING, TRANSITION_PROPOSAL_ACCEPTED);
        registerTransition(STATE_COMPUTING, STATE_WAITING, TRANSITION_COMPUTATION_FINISHED);

        logger.log(Logger.INFO, "Поведение координатора запущено у агента " + agent.getLocalName());
    }

    private void updateCalculatorsList() {
        DFAgentDescription template = new DFAgentDescription();
        ServiceDescription sd = new ServiceDescription();
        sd.setType("sum-calculator");
        template.addServices(sd);

        try {
            DFAgentDescription[] result = DFService.search(myAgent, template);
            List<String> newList = new ArrayList<>();
            for (DFAgentDescription dfd : result) {
                String name = dfd.getName().getLocalName();
                
                if (!name.equals(myAgent.getLocalName())) {
                    newList.add(name);
                }
            }

            if (!newList.equals(currentCalculators)) {
                currentCalculators = newList;
                logger.log(Logger.WARNING, "Координатор " + myAgent.getLocalName()
                        + ": список вычислителей обновлен. Найдено: "
                        + currentCalculators.size() + " -> " + currentCalculators);
            }
        } catch (FIPAException e) {
            logger.log(Logger.WARNING, "Ошибка поиска в DF: " + e.getMessage());
        }
    }

    private class WaitingBehaviour extends SimpleBehaviour {
        @Override
        public void action() {
            ACLMessage msg = myAgent.receive();
            if (msg == null) {
                Task1zCoordinatorBehaviour.this.block(200);
                return;
            }

            if (isKillMessage(msg)) {
                ((Task1zCalculatorAgent) myAgent).killCoordinator("получена команда kill");
                return;
            }

            int performative = msg.getPerformative();
            if (performative == ACLMessage.CFP && "sum".equals(msg.getLanguage())) {
                handleCfp(msg);
            } else if (performative == ACLMessage.ACCEPT_PROPOSAL) {
                handleAcceptProposal(msg);
            } else if (performative == ACLMessage.REJECT_PROPOSAL) {
                handleRejectProposal(msg);
            } else {
                logger.log(Logger.WARNING, "Координатор " + myAgent.getLocalName()
                        + " в состоянии ОЖИДАНИЕ проигнорировал сообщение "
                        + ACLMessage.getPerformative(performative)
                        + " от " + msg.getSender().getLocalName());
            }
        }

        @Override
        public boolean done() {
            return proposalAccepted;
        }

        @Override
        public int onEnd() {
            return TRANSITION_PROPOSAL_ACCEPTED;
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

            ACLMessage msg = myAgent.receive();
            if (msg != null) {
                if (isKillMessage(msg)) {
                    ((Task1zCalculatorAgent) myAgent).killCoordinator("получена команда kill");
                    return;
                }

                int performative = msg.getPerformative();
                if (performative == ACLMessage.CFP || performative == ACLMessage.REQUEST) {
                    sendRefuse(msg, "Координатор занят вычислением");
                    logger.log(Logger.WARNING, "Координатор " + myAgent.getLocalName()
                            + " занят: отправлен REFUSE агенту " + msg.getSender().getLocalName()
                            + " (ID: " + msg.getConversationId() + ")");
                } else if (performative == ACLMessage.CONFIRM
                        || performative == ACLMessage.FAILURE
                        || performative == ACLMessage.REFUSE) {
                    handleCalculatorReply(msg);
                } else {
                    logger.log(Logger.WARNING, "Координатор " + myAgent.getLocalName()
                            + " в состоянии ВЫЧИСЛЕНИЕ проигнорировал сообщение "
                            + ACLMessage.getPerformative(performative)
                            + " от " + msg.getSender().getLocalName());
                }
            }

            checkCompletion();

            if (!computationFinished) {
                Task1zCoordinatorBehaviour.this.block(100);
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

    private void handleCfp(ACLMessage msg) {
        String content = msg.getContent();
        logger.log(Logger.INFO, "Координатор " + myAgent.getLocalName()
                + " получил CFP на сумму: " + content
                + " от " + msg.getSender().getLocalName()
                + " (ID: " + msg.getConversationId() + ")");

        if (hasPendingProposal) {
            sendRefuse(msg, "У координатора уже есть необработанное предложение");
            return;
        }

        updateCalculatorsList();
        if (currentCalculators.isEmpty()) {
            sendRefuse(msg, "Нет доступных вычислителей");
            return;
        }

        try {
            String[] parts = content.split(",");
            int a = Integer.parseInt(parts[0].trim());
            int b = Integer.parseInt(parts[1].trim());

            if (a > b) {
                sendRefuse(msg, "Неверный диапазон: A должно быть не больше B");
                return;
            }

            pendingCfp = msg;
            pendingA = a;
            pendingB = b;
            pendingConvId = msg.getConversationId();
            hasPendingProposal = true;

            ACLMessage propose = msg.createReply();
            propose.setPerformative(ACLMessage.PROPOSE);
            propose.setProtocol(FIPANames.InteractionProtocol.FIPA_CONTRACT_NET);
            propose.setContent("Готов вычислить " + a + "," + b);
            myAgent.send(propose);

            logger.log(Logger.INFO, "Координатор " + myAgent.getLocalName()
                    + " отправил PROPOSE на " + a + "," + b
                    + " (ID: " + pendingConvId + ")");
        } catch (Exception e) {
            logger.log(Logger.WARNING, "Неверный формат CFP: " + content);
            sendRefuse(msg, "Неверный формат. Ожидается: A,B");
        }
    }

    private void handleAcceptProposal(ACLMessage msg) {
        logger.log(Logger.INFO, "Координатор " + myAgent.getLocalName()
                + " получил ACCEPT_PROPOSAL от " + msg.getSender().getLocalName()
                + " (ID: " + msg.getConversationId() + ")");

        if (!hasPendingProposal || pendingConvId == null
                || !pendingConvId.equals(msg.getConversationId())) {
            logger.log(Logger.WARNING, "ACCEPT_PROPOSAL не соответствует ни одному предложению.");
            sendRefuse(msg, "Нет соответствующего предложения");
            return;
        }

        activeRequest = pendingCfp;
        activeA = pendingA;
        activeB = pendingB;
        activeConvId = (pendingConvId != null && !pendingConvId.isEmpty())
                ? pendingConvId
                : UUID.randomUUID().toString();

        responses.clear();
        expectedReplies = 0;
        totalSum = 0;
        failed = false;

        proposalAccepted = true;
        computationStarted = false;
        computationFinished = false;
        hasPendingProposal = false;
        pendingCfp = null;

        logger.log(Logger.INFO, "Координатор " + myAgent.getLocalName()
                + " переходит в состояние ВЫЧИСЛЕНИЕ (ID: " + activeConvId + ")");
    }

    private void handleRejectProposal(ACLMessage msg) {
        if (hasPendingProposal && pendingConvId != null
                && pendingConvId.equals(msg.getConversationId())) {
            hasPendingProposal = false;
            pendingCfp = null;
            logger.log(Logger.INFO, "Координатор " + myAgent.getLocalName()
                    + " получил REJECT_PROPOSAL, предложение снято (ID: " + msg.getConversationId() + ")");
        } else {
            logger.log(Logger.WARNING, "Получен REJECT_PROPOSAL с неизвестным ConversationId: "
                    + msg.getConversationId());
        }
    }

    private void startComputation() {
        updateCalculatorsList();

        if (activeRequest == null) {
            computationFinished = true;
            return;
        }

        if (currentCalculators.isEmpty()) {
            logger.log(Logger.WARNING, "Нет доступных вычислителей для обработки контракта!");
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
                myAgent.send(req);
                logger.log(Logger.INFO, "Координатор " + myAgent.getLocalName()
                        + ": запрос " + calcs[i] + " " + currentStart + "-" + currentEnd
                        + " (ID: " + activeConvId + ")");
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
                logger.log(Logger.INFO, "Координатор " + myAgent.getLocalName()
                        + ": ответ от " + sender + " = " + result + " (ID: " + convId + ")");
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
                logger.log(Logger.WARNING, "Все ответы собраны, но не все вычислители справились (ID: "
                        + activeConvId + ")");
                sendFailure(activeRequest, "Не все вычислители смогли обработать запрос");
            } else {
                logger.log(Logger.INFO, "Все ответы собраны (ID: " + activeConvId
                        + "). Итоговая сумма: " + totalSum);

                ACLMessage reply = activeRequest.createReply();
                reply.setPerformative(ACLMessage.INFORM);
                reply.setProtocol(FIPANames.InteractionProtocol.FIPA_CONTRACT_NET);
                reply.setContent(String.valueOf(totalSum));
                myAgent.send(reply);
            }
            finishComputation();
        }
    }

    private void finishComputation() {
        activeRequest = null;
        proposalAccepted = false;
        computationFinished = true;

        logger.log(Logger.INFO, "Координатор " + myAgent.getLocalName()
                + " вернулся в состояние ОЖИДАНИЕ CFP.");
    }

    private void sendRefuse(ACLMessage request, String reason) {
        ACLMessage reply = request.createReply();
        reply.setPerformative(ACLMessage.REFUSE);
        reply.setContent(reason);
        myAgent.send(reply);
    }

    private boolean isKillMessage(ACLMessage msg) {
        if (msg.getPerformative() != ACLMessage.REQUEST) {
            return false;
        }
        String content = msg.getContent();
        if (content == null) {
            return false;
        }
        String command = content.trim();
        return command.equalsIgnoreCase("kill") || command.equalsIgnoreCase("shutdown");
    }

    private void sendFailure(ACLMessage request, String reason) {
        if (request == null) {
            return;
        }
        ACLMessage reply = request.createReply();
        reply.setPerformative(ACLMessage.FAILURE);
        reply.setContent(reason);
        myAgent.send(reply);
    }
}
