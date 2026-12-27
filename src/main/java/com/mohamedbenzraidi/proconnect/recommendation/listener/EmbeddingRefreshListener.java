package com.mohamedbenzraidi.proconnect.recommendation.listener;

import com.mohamedbenzraidi.proconnect.recommendation.embedding.EmbeddingRefreshResult;
import com.mohamedbenzraidi.proconnect.recommendation.embedding.EmbeddingTarget;
import com.mohamedbenzraidi.proconnect.recommendation.event.EmbeddingRefreshEvent;
import com.mohamedbenzraidi.proconnect.recommendation.service.EmbeddingService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

@Slf4j
@Component
public class EmbeddingRefreshListener {

    private final EmbeddingService embeddingService;
    private final Executor executor;
    private final boolean enabled;

    public EmbeddingRefreshListener(
            EmbeddingService embeddingService,

            @Qualifier("embeddingExecutor")
            Executor executor,

            @Value("${recommendation.embedding.enabled:false}")
            boolean enabled
    ){
        this.embeddingService = embeddingService;
        this.executor = executor;
        this.enabled = enabled;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onEmbeddingRefresh(EmbeddingRefreshEvent event){
        submit(event.target(), event.entityId());
    }

    public void submit(EmbeddingTarget target, UUID entityId){
        if(!enabled) return;

        try {
            executor.execute(() -> refresh(target, entityId));
        }catch (RejectedExecutionException e){
            log.warn(
                    "Embedding queue full for {} {}",
                    target,
                    entityId
            );
        }
    }

    private void refresh(EmbeddingTarget target, UUID entityId){
        try {
            EmbeddingRefreshResult result = executeRefresh(target, entityId);

            if(result == EmbeddingRefreshResult.STALE){
                result =  executeRefresh(target, entityId);
            }

            log.debug(
                    "Embedding refresh: {} {} -> {}",
                    target,
                    entityId,
                    result
            );
        } catch (RuntimeException e) {
            log.warn(
                    "Embedding refresh failed for {} {}",
                    target,
                    entityId,
                    e
            );
        }
    }


    private EmbeddingRefreshResult executeRefresh(EmbeddingTarget target, UUID entityId){
        return switch (target){
            case OPPORTUNITY -> embeddingService.refreshOpportunity(entityId);
            case PROFILE -> embeddingService.refreshProfile(entityId);
        };
    }





}
