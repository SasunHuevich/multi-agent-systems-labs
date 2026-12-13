import jade.core.Agent;
import jade.core.AID;
import jade.core.behaviours.CyclicBehaviour;
import jade.core.behaviours.TickerBehaviour;
import jade.lang.acl.ACLMessage;
import jade.util.Logger;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class Task1gCustomerAgent extends Agent {
    private static final long REQUEST_INTERVAL_MS = 10000;

    private Logger logger;

    private String coordinator1;
    private String coordinator2;

    private int round = 0;
    private long startTime;
    private final Map<String, Long> expected = new HashMap<>();
    private final Set<String> answered = new HashSet<>();

    protected void setup() {
        logger = Logger.getMyLogger(getLocalName());

        Object[] args = getArguments();
        if (args == null || args.length < 2) {
            logger.log(Logger.SEVERE, "Заказчику нужны имена двух координаторов в аргументах.");
            doDelete();
            return;
        }

        coordinator1 = String.valueOf(args[0]);
        coordinator2 = String.valueOf(args[1]);

        logger.log(Logger.INFO, "Заказчик " + getLocalName() + " запущен. Координаторы: "
                + coordinator1 + ", " + coordinator2);

        addBehaviour(new TickerBehaviour(this, REQUEST_INTERVAL_MS) {
            protected void onTick() {
                round++;
                startTime = System.currentTimeMillis();

                expected.clear();
                answered.clear();

                // Два запроса разным координаторам одновременно
                sendRequest(coordinator1, "customer-1-100-" + round, 1, 100);
                sendRequest(coordinator2, "customer-101-200-" + round, 101, 200);

                logger.log(Logger.INFO, "Раунд " + round
                        + ": заказчик отправил два запроса двум разным координаторам одновременно.");
            }
        });

        addBehaviour(new MyBehaviour());
    }

    private void sendRequest(String coordinator, String conversationId, int a, int b) {
        expected.put(conversationId, sumRange(a, b));

        ACLMessage req = new ACLMessage(ACLMessage.REQUEST);
        req.addReceiver(new AID(coordinator, AID.ISLOCALNAME));
        req.setLanguage("sum");
        req.setConversationId(conversationId);
        req.setContent(a + "," + b);
        send(req);
    }

    private class MyBehaviour extends CyclicBehaviour {
        public void action() {
            ACLMessage msg = receive();
            if (msg != null) {
                String convId = msg.getConversationId();
                int performative = msg.getPerformative();
                String content = msg.getContent();

                logger.log(Logger.INFO, "Заказчик получил " + ACLMessage.getPerformative(performative)
                        + " от " + msg.getSender().getLocalName()
                        + " (ID: " + convId + "): " + content);

                if (performative == ACLMessage.CONFIRM) {
                    long elapsed = System.currentTimeMillis() - startTime;
                    Long exp = expected.get(convId);
                    boolean ok = exp != null && String.valueOf(exp).equals(content);

                    logger.log(Logger.INFO, "Запрос " + convId + " выполнен за " + elapsed + " мс. "
                            + "Получено: " + content + ", ожидалось: " + exp
                            + (ok ? " (OK)" : " (ОШИБКА)"));

                    answered.add(convId);

                    if (answered.size() >= expected.size()) {
                        logger.log(Logger.INFO, "Раунд " + round + " завершен. Если каждый запрос занял около 3 секунд, "
                                + "вычислители обрабатывали их параллельно.\n");
                    }
                } else if (performative == ACLMessage.REFUSE) {
                    logger.log(Logger.WARNING, "Заказчик получил REFUSE по запросу " + convId + ": " + content);
                } else if (performative == ACLMessage.FAILURE) {
                    logger.log(Logger.WARNING, "Заказчик получил FAILURE по запросу " + convId + ": " + content);
                }
            } else {
                block();
            }
        }
    }

    private long sumRange(int a, int b) {
        long sum = 0;
        for (int i = a; i <= b; i++) {
            sum += i;
        }
        return sum;
    }
}
