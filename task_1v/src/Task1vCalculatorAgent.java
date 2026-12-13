import jade.core.Agent;
import jade.core.behaviours.FSMBehaviour;
import jade.core.behaviours.SimpleBehaviour;
import jade.domain.DFService;
import jade.domain.FIPAAgentManagement.DFAgentDescription;
import jade.domain.FIPAAgentManagement.ServiceDescription;
import jade.domain.FIPAException;
import jade.lang.acl.ACLMessage;
import jade.util.Logger;

public class Task1vCalculatorAgent extends Agent {
    private static final String STATE_WAITING = "waiting";
    private static final String STATE_COMPUTING = "computing";

    private static final int TRANSITION_REQUEST_RECEIVED = 1;
    private static final int TRANSITION_COMPUTATION_FINISHED = 0;

    // Искусственная задержка нужна, чтобы успеть вручную продемонстрировать ответ REFUSE.
    private static final long COMPUTATION_TIME_MS = 10000;

    private Logger logger;
    private FSMBehaviour fsm;

    private ACLMessage activeRequest;
    private int activeA;
    private int activeB;
    private long computationFinishTime;

    private boolean requestAccepted = false;
    private boolean computationStarted = false;
    private boolean computationFinished = false;

    protected void setup() {
        logger = Logger.getMyLogger(getLocalName());
        logger.log(Logger.INFO, "Вычислитель " + getLocalName() + " запущен и находится в состоянии ОЖИДАНИЕ (готов к вычислению).");

        DFAgentDescription dfd = new DFAgentDescription();
        dfd.setName(getAID());

        ServiceDescription sd = new ServiceDescription();
        sd.setType("sum-calculator");
        sd.setName(getLocalName());

        dfd.addServices(sd);

        try {
            DFService.register(this, dfd);
            logger.log(Logger.INFO, "Вычислитель " + getLocalName() + " зарегистрирован в DF.");
        } catch (FIPAException e) {
            logger.log(Logger.SEVERE, "Ошибка регистрации в DF: " + e.getMessage());
            doDelete();
        }

        fsm = new MyFSMBehaviour();
        addBehaviour(fsm);
    }

    private class MyFSMBehaviour extends FSMBehaviour {
        MyFSMBehaviour() {
            super(Task1vCalculatorAgent.this);

            registerFirstState(new WaitingBehaviour(), STATE_WAITING);
            registerState(new ComputingBehaviour(), STATE_COMPUTING);

            registerTransition(STATE_WAITING, STATE_COMPUTING, TRANSITION_REQUEST_RECEIVED);
            registerTransition(STATE_COMPUTING, STATE_WAITING, TRANSITION_COMPUTATION_FINISHED);
        }
    }

    // Состояние 1: ожидание запроса
    private class WaitingBehaviour extends SimpleBehaviour {
        @Override
        public void action() {
            ACLMessage msg = receive();
            if (msg == null) {
                fsm.block(200);
                return;
            }

            if (msg.getPerformative() == ACLMessage.REQUEST) {
                if ("sum".equals(msg.getLanguage())) {
                    handleNewRequest(msg);
                } else {
                    logger.log(Logger.WARNING, "Вычислитель в состоянии ОЖИДАНИЕ проигнорировал запрос на неизвестном языке: " + msg.getLanguage());
                }
            } else {
                logger.log(Logger.WARNING, "Вычислитель в состоянии ОЖИДАНИЕ проигнорировал сообщение "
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

    // Состояние 2: выполнение вычисления
    private class ComputingBehaviour extends SimpleBehaviour {
        @Override
        public void action() {
            if (!computationStarted) {
                computationStarted = true;
                computationFinishTime = System.currentTimeMillis() + COMPUTATION_TIME_MS;
                logger.log(Logger.INFO, "Вычислитель " + getLocalName() + " перешел в состояние ВЫЧИСЛЕНИЕ: "
                        + activeA + "-" + activeB
                        + " (ID: " + (activeRequest != null ? activeRequest.getConversationId() : "-") + "). "
                        + "Вычисление займет " + (COMPUTATION_TIME_MS / 1000) + " секунд.");
            }

            ACLMessage msg = receive();
            if (msg != null) {
                if (msg.getPerformative() == ACLMessage.REQUEST) {
                    // Во время вычисления на любой запрос отвечаем отказом
                    ACLMessage reply = msg.createReply();
                    reply.setPerformative(ACLMessage.REFUSE);
                    reply.setContent("Вычислитель занят вычислением");
                    send(reply);
                    logger.log(Logger.WARNING, "Вычислитель " + getLocalName() + " занят: отправлен REFUSE агенту "
                            + msg.getSender().getLocalName()
                            + " (ID: " + msg.getConversationId() + ")");
                } else {
                    logger.log(Logger.WARNING, "Вычислитель в состоянии ВЫЧИСЛЕНИЕ проигнорировал сообщение "
                            + ACLMessage.getPerformative(msg.getPerformative())
                            + " от " + msg.getSender().getLocalName());
                }
            }

            long remaining = computationFinishTime - System.currentTimeMillis();
            if (remaining <= 0) {
                completeComputation();
                return;
            }

            fsm.block(Math.max(1, Math.min(100, remaining)));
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

            requestAccepted = true;
            computationStarted = false;
            computationFinished = false;

            logger.log(Logger.INFO, "Получен запрос на сумму от " + a + " до " + b
                    + " от " + msg.getSender().getLocalName()
                    + " (ID: " + msg.getConversationId() + ")");
        } catch (Exception e) {
            logger.log(Logger.WARNING, "Ошибка парсинга сообщения: " + content);
            sendFailure(msg, "Ошибка формата данных");
        }
    }

    private void completeComputation() {
        if (activeRequest == null) {
            computationFinished = true;
            return;
        }

        int a = activeA;
        int b = activeB;
        int sum = 0;
        for (int i = a; i <= b; i++) {
            sum += i;
        }

        ACLMessage reply = activeRequest.createReply();
        reply.setPerformative(ACLMessage.CONFIRM);
        reply.setContent(String.valueOf(sum));
        send(reply);

        logger.log(Logger.INFO, "Вычислил сумму от " + a + " до " + b + " = " + sum
                + " (ID: " + activeRequest.getConversationId() + ")");

        activeRequest = null;
        requestAccepted = false;
        computationFinished = true;

        logger.log(Logger.INFO, "Вычислитель " + getLocalName() + " вернулся в состояние ОЖИДАНИЕ (готов к вычислению).");
    }

    private void sendFailure(ACLMessage request, String reason) {
        ACLMessage reply = request.createReply();
        reply.setPerformative(ACLMessage.FAILURE);
        reply.setContent(reason);
        send(reply);
    }

    protected void takeDown() {
        try {
            DFService.deregister(this);
            logger.log(Logger.INFO, "Вычислитель " + getLocalName() + " удален из DF.");
        } catch (FIPAException e) {
            e.printStackTrace();
        }
    }
}