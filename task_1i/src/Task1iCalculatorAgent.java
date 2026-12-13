import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.core.behaviours.OneShotBehaviour;
import jade.core.behaviours.ThreadedBehaviourFactory;
import jade.domain.DFService;
import jade.domain.FIPAAgentManagement.DFAgentDescription;
import jade.domain.FIPAAgentManagement.ServiceDescription;
import jade.domain.FIPAException;
import jade.lang.acl.ACLMessage;
import jade.util.Logger;

public class Task1iCalculatorAgent extends Agent {
    // Задержка, чтобы параллельная работа потоков была видна в логах
    private static final long COMPUTATION_TIME_MS = 3000;

    private Logger logger;
    private transient ThreadedBehaviourFactory tbf;

    protected void setup() {
        logger = Logger.getMyLogger(getLocalName());
        logger.log(Logger.INFO, "Вычислитель " + getLocalName() + " запущен и готов принимать запросы от нескольких координаторов.");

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

        tbf = new ThreadedBehaviourFactory();
        addBehaviour(new MyBehaviour());
    }

    private class MyBehaviour extends CyclicBehaviour {
        public void action() {
            ACLMessage msg = receive();
            if (msg == null) {
                block();
                return;
            }

            if (msg.getPerformative() == ACLMessage.REQUEST && "sum".equals(msg.getLanguage())) {
                String content = msg.getContent();
                try {
                    String[] parts = content.split(",");
                    int a = Integer.parseInt(parts[0].trim());
                    int b = Integer.parseInt(parts[1].trim());

                    if (a > b) {
                        sendFailure(msg, "Неверный диапазон: A должно быть не больше B");
                        return;
                    }

                    logger.log(Logger.INFO, "Принял запрос " + a + "-" + b
                            + " от " + msg.getSender().getLocalName()
                            + " (ID: " + msg.getConversationId() + "). Запускаю вычисление в отдельном потоке.");

                    // Каждый запрос обрабатывается своим одноразовым поведением в отдельном потоке.
                    // Поэтому вычислитель может одновременно обслуживать несколько координаторов.
                    Task1iCalculatorAgent.this.addBehaviour(tbf.wrap(new ComputeBehaviour(a, b, msg)));
                } catch (Exception e) {
                    logger.log(Logger.WARNING, "Ошибка парсинга сообщения: " + content);
                    sendFailure(msg, "Ошибка формата данных");
                }
            } else {
                logger.log(Logger.WARNING, "Вычислитель " + getLocalName() + " проигнорировал сообщение "
                        + ACLMessage.getPerformative(msg.getPerformative())
                        + " от " + msg.getSender().getLocalName());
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
            Task1iCalculatorAgent.this.send(reply);

            logger.log(Logger.INFO, "[" + threadName + "] Завершил вычисление " + a + "-" + b
                    + " = " + sum
                    + " за " + (System.currentTimeMillis() - started) + " мс"
                    + " (ID: " + request.getConversationId() + ")");
        }
    }

    @Override
    protected void afterMove() {
        if (logger == null) {
            logger = Logger.getMyLogger(getLocalName());
        }
        
        tbf = new ThreadedBehaviourFactory();
        logger.log(Logger.INFO, "Вычислитель " + getLocalName()
                + " прибыл в контейнер " + here().getName());
    }

    private void sendFailure(ACLMessage request, String reason) {
        ACLMessage reply = request.createReply();
        reply.setPerformative(ACLMessage.FAILURE);
        reply.setContent(reason);
        send(reply);
    }

    protected void takeDown() {
        tbf.interrupt();
        try {
            DFService.deregister(this);
            logger.log(Logger.INFO, "Вычислитель " + getLocalName() + " удален из DF.");
        } catch (FIPAException e) {
            e.printStackTrace();
        }
    }
}
