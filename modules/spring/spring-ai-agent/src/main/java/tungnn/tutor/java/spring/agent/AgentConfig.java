package tungnn.tutor.java.spring.agent;

import org.springframework.ai.agent.Agent;
import org.springframework.ai.agent.checkpoint.CheckpointStore;
import org.springframework.ai.agent.checkpoint.FileCheckpointStore;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class AgentConfig {

    @Bean
    CheckpointStore checkpointStore(AgentProperties properties) {
        return new FileCheckpointStore(properties.checkpointDir().toFile());
    }

    @Bean
    Agent<AdoptionRequest, PickupConfirmation> adoptionAgent(
            ChatModel chatModel, DogRepository dogs, CheckpointStore checkpointStore, AgentProperties properties) {
        return new AdoptionGraph(chatModel, dogs, properties.maxMatchAttempts()).agent(checkpointStore);
    }
}
