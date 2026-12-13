import jade.core.Profile;
import jade.core.ProfileImpl;
import jade.core.Runtime;
import jade.wrapper.AgentContainer;
import jade.wrapper.AgentController;

public class Main {
    public static void main(String[] args) {
        try {
            Runtime rt = Runtime.instance();
            Profile p = new ProfileImpl();
            p.setParameter(Profile.GUI, "true");
            
            AgentContainer mainContainer = rt.createMainContainer(p);

            Object[][] agents = {
                {"A", new String[]{"E", "B"}},
                {"B", new String[]{"A", "C"}},
                {"C", new String[]{"B", "D"}},
                {"D", new String[]{"C", "E"}},
                {"E", new String[]{"D", "A"}}
            };

            for (Object[] agentData : agents) {
                String name = (String) agentData[0];
                String[] neighbors = (String[]) agentData[1];
                
                AgentController agent = mainContainer.createNewAgent(
                    name,
                    "Task2aAgent",
                    new Object[]{ neighbors }
                );
                agent.start();
            }

            System.out.println("Граф запущен. Агенты: A, B, C, D, E");

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}