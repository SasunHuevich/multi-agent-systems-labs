import jade.core.Agent;
import jade.core.AID;
import jade.core.behaviours.CyclicBehaviour;
import jade.lang.acl.ACLMessage;
import jade.util.Logger;

import java.util.*;

public class Task2vAgent extends Agent {
    private Logger logger;
    private List<String> neighbors = new ArrayList<>();

    protected void setup() {
        logger = Logger.getMyLogger(getLocalName());
        
        Object[] args = getArguments();
        if (args != null && args.length > 0) {
            neighbors = Arrays.asList((String[]) args[0]);
        }
        
        logger.log(Logger.INFO, "Агент " + getLocalName() + " запущен. Соседи: " + neighbors);

        addBehaviour(new MyBehaviour());
    }

    private class MyBehaviour extends CyclicBehaviour {
        private Map<String, SearchState> activeSearches = new HashMap<>();

        // Защита от повторной обработки одного и того же поиска,
        // когда запрос приходит по другому пути в циклическом графе
        private final Set<String> seenRequests = new HashSet<>();

        @Override
        public void action() {
            ACLMessage msg = receive();
            if (msg != null) {
                if (msg.getPerformative() == ACLMessage.REQUEST) {
                    handleRequest(msg);
                } else if (msg.getPerformative() == ACLMessage.CONFIRM || msg.getPerformative() == ACLMessage.DISCONFIRM) {
                    handleResponse(msg);
                } else if (msg.getPerformative() == ACLMessage.INFORM) {
                    handleInternalSearch(msg);
                } else if (msg.getPerformative() == ACLMessage.PROPOSE) {
                    handleInternalResponse(msg);
                }
            } else {
                block();
            }
        }

        private void handleRequest(ACLMessage msg) {
            String target = msg.getContent();
            String requestId = UUID.randomUUID().toString();
            String initiator = getLocalName();

            seenRequests.add(requestId);

            logger.log(Logger.INFO, "Получен запрос на поиск пути к " + target + " от " + msg.getSender().getLocalName());

            if (getLocalName().equals(target)) {
                ACLMessage reply = msg.createReply();
                reply.setPerformative(ACLMessage.CONFIRM);
                reply.setContent(getLocalName());
                send(reply);
                return;
            }

            SearchState state = new SearchState(requestId, target, initiator, msg);
            state.parent = msg.getSender();
            state.visited.add(getLocalName());
            activeSearches.put(requestId, state);

            for (String neighbor : neighbors) {
                sendSearchRequest(neighbor, target, requestId, initiator, state.visited);
            }
        }

        private void handleInternalSearch(ACLMessage msg) {
            String content = msg.getContent();
            String[] parts = content.split("\\|");
            if (parts.length < 4) return;

            String target = parts[0];
            String requestId = parts[1];
            String initiator = parts[2];
            Set<String> visited = new HashSet<>(Arrays.asList(parts[3].split(",")));

            if (visited.contains(getLocalName())) {
                logger.log(Logger.INFO, "Агент " + getLocalName()
                        + " уже есть в пути поиска " + requestId
                        + " — сообщение по циклу отброшено.");
                return;
            }

            if (seenRequests.contains(requestId)) {
                logger.log(Logger.INFO, "Агент " + getLocalName()
                        + " уже обрабатывал поиск " + requestId
                        + " — повторный запрос по циклу проигнорирован.");
                return;
            }
            seenRequests.add(requestId);

            logger.log(Logger.INFO, "Агент " + getLocalName() + " получил поиск " + target
                    + " от " + msg.getSender().getLocalName()
                    + " (ID: " + requestId + "), путь: " + visited);

            if (getLocalName().equals(target)) {
                ACLMessage reply = msg.createReply();
                reply.setPerformative(ACLMessage.PROPOSE);
                reply.setContent(getLocalName());
                reply.setConversationId(requestId);
                send(reply);
                return;
            }

            SearchState state = new SearchState(requestId, target, initiator, null);
            state.parent = msg.getSender();
            activeSearches.put(requestId, state);

            visited.add(getLocalName());
            String sender = msg.getSender().getLocalName();
            for (String neighbor : neighbors) {
                if (!neighbor.equals(sender) && !visited.contains(neighbor)) {
                    sendSearchRequest(neighbor, target, requestId, initiator, visited);
                }
            }
        }

        private void sendSearchRequest(String neighbor, String target, String requestId, String initiator, Set<String> visited) {
            ACLMessage req = new ACLMessage(ACLMessage.INFORM);
            req.addReceiver(new AID(neighbor, AID.ISLOCALNAME));
            StringBuilder sb = new StringBuilder();
            sb.append(target).append("|")
              .append(requestId).append("|")
              .append(initiator).append("|")
              .append(String.join(",", visited));
            req.setContent(sb.toString());
            req.setConversationId(requestId);
            send(req);
        }

        private void handleInternalResponse(ACLMessage msg) {
            String requestId = msg.getConversationId();
            String pathSegment = msg.getContent();
            
            SearchState state = activeSearches.get(requestId);
            if (state == null || state.found) {
                logger.log(Logger.INFO, "Агент " + getLocalName()
                        + " проигнорировал поздний ответ по поиску " + requestId);
                return;
            }

            String fullPath = getLocalName() + "\n" + pathSegment;
            logger.log(Logger.INFO, "Агент " + getLocalName()
                    + " строит путь: " + fullPath.replace("\n", " -> ")
                    + " (ID: " + requestId + ")");
            
            if (state.originalRequest != null) {
                state.found = true;
                ACLMessage reply = state.originalRequest.createReply();
                reply.setPerformative(ACLMessage.CONFIRM);
                reply.setContent(fullPath);
                send(reply);
                activeSearches.remove(requestId);
            } else {
                state.found = true;
                ACLMessage reply = new ACLMessage(ACLMessage.PROPOSE);
                reply.addReceiver(state.parent);
                reply.setContent(fullPath);
                reply.setConversationId(requestId);
                send(reply);
                activeSearches.remove(requestId);
            }
        }

        private void handleResponse(ACLMessage msg) {
            logger.log(Logger.INFO, "Получен ответ: " + msg.getContent());
        }

        private class SearchState {
            String requestId;
            String target;
            String initiator;
            ACLMessage originalRequest;
            AID parent;
            Set<String> visited = new HashSet<>();
            boolean found = false;

            SearchState(String requestId, String target, String initiator, ACLMessage originalRequest) {
                this.requestId = requestId;
                this.target = target;
                this.initiator = initiator;
                this.originalRequest = originalRequest;
            }
        }
    }
}