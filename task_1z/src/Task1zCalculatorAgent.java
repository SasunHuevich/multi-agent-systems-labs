import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.core.behaviours.OneShotBehaviour;
import jade.core.behaviours.ThreadedBehaviourFactory;
import jade.core.behaviours.TickerBehaviour;
import jade.domain.DFService;
import jade.domain.FIPAAgentManagement.DFAgentDescription;
import jade.domain.FIPAAgentManagement.ServiceDescription;
import jade.domain.FIPAException;
import jade.lang.acl.ACLMessage;
import jade.lang.acl.MessageTemplate;
import jade.util.Logger;

public class Task1zCalculatorAgent extends Agent {
    private static final long COORDINATOR_CHECK_INTERVAL_MS = 2000;
    private static final long COMPUTATION_TIME_MS = 3000;

    private Logger logger;
    private ThreadedBehaviourFactory tbf;

    private CalculatorBehaviour calculatorBehaviour;
    private boolean coordinator = false;
    private boolean electionInProgress = false;

    protected void setup() {
        logger = Logger.getMyLogger(getLocalName());
        logger.log(Logger.INFO, "Вычислитель " + getLocalName() + " запущен.");

        registerCalculatorService();

        tbf = new ThreadedBehaviourFactory();
        calculatorBehaviour = new CalculatorBehaviour();
        addBehaviour(calculatorBehaviour);

        addBehaviour(new TickerBehaviour(this, COORDINATOR_CHECK_INTERVAL_MS) {
            protected void onTick() {
                if (coordinator || electionInProgress) {
                    return;
                }
                if (coordinatorExists()) {
                    return;
                }

                electionInProgress = true;
                logger.log(Logger.INFO, "Агент " + getLocalName()
                        + ": координатор не найден. Запускаю выборы.");
                addBehaviour(new Task1zElectionBehaviour(
                        Task1zCalculatorAgent.this,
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

        if (coordinatorExists()) {
            logger.log(Logger.WARNING, "Агент " + getLocalName()
                    + " не становится координатором: координатор уже есть.");
            return;
        }

        coordinator = true;
        electionInProgress = false;

        logger.log(Logger.INFO, "Вычислитель " + getLocalName()
                + " назначен координатором. Меняю роль.");

        addBehaviour(new Task1zCoordinatorBehaviour(this));

        registerCoordinatorTransition();

        if (calculatorBehaviour != null) {
            removeBehaviour(calculatorBehaviour);
        }

        if (registerCoordinatorService()) {
            logger.log(Logger.INFO, "Координатор " + getLocalName()
                    + " зарегистрирован в DF как sum-coordinator.");
        } else {
            logger.log(Logger.SEVERE, "Координатор " + getLocalName()
                    + " НЕ зарегистрирован в DF как sum-coordinator.");
        }
    }

    private void registerCoordinatorTransition() {
        DFAgentDescription dfd = new DFAgentDescription();
        dfd.setName(getAID());

        ServiceDescription calcSd = new ServiceDescription();
        calcSd.setType("sum-calculator");
        calcSd.setName(getLocalName() + "-calc");
        dfd.addServices(calcSd);

        ServiceDescription coordSd = new ServiceDescription();
        coordSd.setType("sum-coordinator");
        coordSd.setName(getLocalName() + "-coord");
        dfd.addServices(coordSd);

        try {
            DFService.modify(this, dfd);
        } catch (FIPAException e) {
            logger.log(Logger.WARNING, "Не удалось выполнить промежуточную регистрацию в DF: "
                    + e.getMessage());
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

    public boolean coordinatorExists() {
        DFAgentDescription template = new DFAgentDescription();
        ServiceDescription sd = new ServiceDescription();
        sd.setType("sum-coordinator");
        template.addServices(sd);

        try {
            return DFService.search(this, template).length > 0;
        } catch (FIPAException e) {
            logger.log(Logger.WARNING, "Ошибка поиска координатора в DF: " + e.getMessage());
            return false;
        }
    }

    public void electionFinished() {
        electionInProgress = false;
    }

    // Kill-switch координатора
    public void killCoordinator(String reason) {
        logger.log(Logger.WARNING, "Kill-switch: координатор " + getLocalName()
                + " завершает работу (" + reason + ").");
        doDelete();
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

                Task1zCalculatorAgent.this.addBehaviour(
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
            Task1zCalculatorAgent.this.send(reply);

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
