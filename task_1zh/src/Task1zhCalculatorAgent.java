import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.core.behaviours.OneShotBehaviour;
import jade.core.behaviours.ThreadedBehaviourFactory;
import jade.core.behaviours.WakerBehaviour;
import jade.domain.DFService;
import jade.domain.FIPAAgentManagement.DFAgentDescription;
import jade.domain.FIPAAgentManagement.ServiceDescription;
import jade.domain.FIPAException;
import jade.lang.acl.ACLMessage;
import jade.lang.acl.MessageTemplate;
import jade.util.Logger;

public class Task1zhCalculatorAgent extends Agent {
    public static final int EXPECTED_CALCULATORS = 3;

    private static final long ELECTION_DELAY_MS = 2000;
    private static final long COMPUTATION_TIME_MS = 3000;

    private Logger logger;
    private ThreadedBehaviourFactory tbf;

    private CalculatorBehaviour calculatorBehaviour;
    private boolean coordinator = false;

    protected void setup() {
        logger = Logger.getMyLogger(getLocalName());
        logger.log(Logger.INFO, "Вычислитель " + getLocalName() + " запущен.");

        registerCalculatorService();

        tbf = new ThreadedBehaviourFactory();
        calculatorBehaviour = new CalculatorBehaviour();
        addBehaviour(calculatorBehaviour);

        addBehaviour(new WakerBehaviour(this, ELECTION_DELAY_MS) {
            protected void onWake() {
                addBehaviour(new Task1zhElectionBehaviour(
                        Task1zhCalculatorAgent.this,
                        EXPECTED_CALCULATORS,
                        "coordinator-election"));
            }
        });
    }

    private void registerCalculatorService() {
        DFAgentDescription dfd = new DFAgentDescription();
        dfd.setName(getAID());

        ServiceDescription sd = new ServiceDescription();
        sd.setType("sum-calculator");
        sd.setName(getLocalName() + "-calc");

        dfd.addServices(sd);

        try {
            DFService.register(this, dfd);
            logger.log(Logger.INFO, "Вычислитель " + getLocalName() + " зарегистрирован в DF как sum-calculator.");
        } catch (FIPAException e) {
            logger.log(Logger.SEVERE, "Ошибка регистрации в DF: " + e.getMessage());
            doDelete();
        }
    }

    public void becomeCoordinator() {
        if (coordinator) {
            return;
        }
        coordinator = true;

        logger.log(Logger.INFO, "Вычислитель " + getLocalName()
                + " назначен координатором. Меняю роль.");

        if (calculatorBehaviour != null) {
            removeBehaviour(calculatorBehaviour);
        }

        addBehaviour(new Task1zhCoordinatorBehaviour(this));

        if (registerCoordinatorService()) {
            logger.log(Logger.INFO, "Координатор " + getLocalName()
                    + " зарегистрирован в DF как sum-coordinator.");
        } else {
            logger.log(Logger.SEVERE, "Координатор " + getLocalName()
                    + " НЕ зарегистрирован в DF как sum-coordinator.");
        }
    }

    private boolean registerCoordinatorService() {
        DFAgentDescription dfd = new DFAgentDescription();
        dfd.setName(getAID());

        ServiceDescription coordSd = new ServiceDescription();
        coordSd.setType("sum-coordinator");
        coordSd.setName(getLocalName() + "-coord");
        dfd.addServices(coordSd);

        try {
            DFService.modify(this, dfd);
            return true;
        } catch (FIPAException e) {
            logger.log(Logger.WARNING, "Не удалось изменить регистрацию в DF: " + e.getMessage());

            try {
                DFService.register(this, dfd);
                return true;
            } catch (FIPAException e2) {
                logger.log(Logger.SEVERE, "Ошибка регистрации координатора в DF: " + e2.getMessage());
                return false;
            }
        }
    }

    public boolean isCoordinator() {
        return coordinator;
    }

    private class CalculatorBehaviour extends CyclicBehaviour {
        public void action() {
            ACLMessage msg = receive(MessageTemplate.MatchPerformative(ACLMessage.REQUEST));
            if (msg == null) {
                block();
                return;
            }

            if (!"sum".equals(msg.getLanguage())) {
                return;
            }

            String content = msg.getContent();
            try {
                String[] parts = content.split(",");
                int a = Integer.parseInt(parts[0].trim());
                int b = Integer.parseInt(parts[1].trim());

                if (a > b) {
                    sendFailure(msg, "Неверный диапазон: A должно быть не больше B");
                    return;
                }

                logger.log(Logger.INFO, "Вычислитель " + getLocalName()
                        + " принял запрос " + a + "-" + b
                        + " от " + msg.getSender().getLocalName()
                        + " (ID: " + msg.getConversationId() + ").");

                Task1zhCalculatorAgent.this.addBehaviour(
                        tbf.wrap(new ComputeBehaviour(a, b, msg)));
            } catch (Exception e) {
                logger.log(Logger.WARNING, "Ошибка парсинга сообщения: " + content);
                sendFailure(msg, "Ошибка формата данных");
            }
        }
    }

    private class ComputeBehaviour extends OneShotBehaviour {
        private final int a;
        private final int b;
        private final ACLMessage request;

        ComputeBehaviour(int a, int b, ACLMessage request) {
            this.a = a;
            this.b = b;
            this.request = request;
        }

        public void action() {
            String threadName = Thread.currentThread().getName();
            long started = System.currentTimeMillis();

            logger.log(Logger.INFO, "[" + threadName + "] Начал вычисление " + a + "-" + b
                    + " для " + request.getSender().getLocalName()
                    + " (ID: " + request.getConversationId() + ")");

            try {
                Thread.sleep(COMPUTATION_TIME_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                logger.log(Logger.WARNING, "[" + threadName + "] Вычисление " + a + "-" + b + " прервано.");
                return;
            }

            int sum = 0;
            for (int i = a; i <= b; i++) {
                sum += i;
            }

            ACLMessage reply = request.createReply();
            reply.setPerformative(ACLMessage.CONFIRM);
            reply.setContent(String.valueOf(sum));
            Task1zhCalculatorAgent.this.send(reply);

            logger.log(Logger.INFO, "[" + threadName + "] Завершил вычисление " + a + "-" + b
                    + " = " + sum
                    + " за " + (System.currentTimeMillis() - started) + " мс"
                    + " (ID: " + request.getConversationId() + ")");
        }
    }

    private void sendFailure(ACLMessage request, String reason) {
        ACLMessage reply = request.createReply();
        reply.setPerformative(ACLMessage.FAILURE);
        reply.setContent(reason);
        send(reply);
    }

    protected void takeDown() {
        if (tbf != null) {
            tbf.interrupt();
        }
        try {
            DFService.deregister(this);
            logger.log(Logger.INFO, "Агент " + getLocalName() + " удален из DF.");
        } catch (FIPAException e) {
            e.printStackTrace();
        }
    }
}
