import jade.core.Profile;
import jade.core.ProfileImpl;
import jade.core.Runtime;
import jade.wrapper.AgentContainer;
import jade.wrapper.AgentController;

public class Main {
    private static final String MAIN_HOST = "127.0.0.1";
    private static final String MAIN_PORT = "1099";
    private static final String AGENT_CONTAINER_NAME = "AgentContainer";

    public static void main(String[] args) {
        try {
            Runtime rt = Runtime.instance();

            Profile mainProfile = new ProfileImpl();
            mainProfile.setParameter(Profile.GUI, "true");
            AgentContainer mainContainer = rt.createMainContainer(mainProfile);

            System.out.println("Главный контейнер запущен.");

            Profile agentProfile = new ProfileImpl();
            agentProfile.setParameter(Profile.MAIN_HOST, MAIN_HOST);
            agentProfile.setParameter(Profile.MAIN_PORT, MAIN_PORT);
            agentProfile.setParameter(Profile.CONTAINER_NAME, AGENT_CONTAINER_NAME);

            AgentContainer agentContainer = rt.createAgentContainer(agentProfile);

            System.out.println("Контейнер агентов '" + AGENT_CONTAINER_NAME + "' подключен к главному.");

            Object[][] agents = {
                {"A", new String[]{"B", "C", "E"}},
                {"B", new String[]{"A", "C", "D"}},
                {"C", new String[]{"A", "B", "D", "E"}},
                {"D", new String[]{"B", "C", "E"}},
                {"E", new String[]{"A", "C", "D"}}
            };

            for (Object[] agentData : agents) {
                String name = (String) agentData[0];
                String[] neighbors = (String[]) agentData[1];

                AgentController agent = agentContainer.createNewAgent(
                    name,
                    "Task2vAgent",
                    new Object[]{ neighbors }
                );
                agent.start();
            }

            System.out.println("Циклический граф запущен в контейнере '" + AGENT_CONTAINER_NAME + "'.");
            System.out.println("Агенты: A, B, C, D, E");
            System.out.println("Главный контейнер содержит только RMA, AMS и DF.");

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
