package com.example.devicematch.repository;

import com.aerospike.client.AerospikeException;
import com.aerospike.client.Bin;
import com.aerospike.client.IAerospikeClient;
import com.aerospike.client.Key;
import com.aerospike.client.Operation;
import com.aerospike.client.Record;
import com.aerospike.client.ResultCode;
import com.aerospike.client.policy.RecordExistsAction;
import com.aerospike.client.policy.WritePolicy;
import com.example.devicematch.config.AerospikeProperties;
import com.example.devicematch.domain.MatchResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AerospikeDeviceRepositoryTest {

    @Mock
    private IAerospikeClient client;

    private AerospikeDeviceRepository repository;

    @BeforeEach
    void setUp() {
        repository = new AerospikeDeviceRepository(client, new AerospikeProperties());
    }

    @Test
    void existingDeviceIsIncrementedWithUpdateOnlyPolicy() {
        when(client.operate(any(WritePolicy.class), any(Key.class), any(Operation[].class)))
                .thenReturn(record(2L));

        MatchResult result = match();

        assertThat(result.created()).isFalse();
        assertThat(result.device().hitCount()).isEqualTo(2L);

        ArgumentCaptor<WritePolicy> policy = ArgumentCaptor.forClass(WritePolicy.class);
        verify(client).operate(policy.capture(), any(Key.class), any(Operation[].class));
        assertThat(policy.getValue().recordExistsAction)
                .isEqualTo(RecordExistsAction.UPDATE_ONLY);
        verify(client, never()).put(any(WritePolicy.class), any(Key.class), any(Bin[].class));
    }

    @Test
    void missingDeviceIsCreatedWithCreateOnlyPolicy() {
        when(client.operate(any(WritePolicy.class), any(Key.class), any(Operation[].class)))
                .thenThrow(new AerospikeException(ResultCode.KEY_NOT_FOUND_ERROR));

        MatchResult result = match();

        assertThat(result.created()).isTrue();
        assertThat(result.device().hitCount()).isEqualTo(1L);

        ArgumentCaptor<WritePolicy> policy = ArgumentCaptor.forClass(WritePolicy.class);
        verify(client).put(policy.capture(), any(Key.class), any(Bin[].class));
        assertThat(policy.getValue().recordExistsAction)
                .isEqualTo(RecordExistsAction.CREATE_ONLY);
    }

    @Test
    void losingCreateRaceRetriesTheUpdateOnlyIncrement() {
        when(client.operate(any(WritePolicy.class), any(Key.class), any(Operation[].class)))
                .thenThrow(new AerospikeException(ResultCode.KEY_NOT_FOUND_ERROR))
                .thenReturn(record(2L));
        doThrow(new AerospikeException(ResultCode.KEY_EXISTS_ERROR))
                .when(client).put(any(WritePolicy.class), any(Key.class), any(Bin[].class));

        MatchResult result = match();

        assertThat(result.created()).isFalse();
        assertThat(result.device().hitCount()).isEqualTo(2L);
        verify(client, times(2))
                .operate(any(WritePolicy.class), any(Key.class), any(Operation[].class));
    }

    @Test
    void unexpectedDatabaseErrorsAreNotRetriedOrHidden() {
        AerospikeException failure = new AerospikeException(ResultCode.TIMEOUT);
        when(client.operate(any(WritePolicy.class), any(Key.class), any(Operation[].class)))
                .thenThrow(failure);

        assertThatThrownBy(this::match)
                .isSameAs(failure);

        verify(client, never()).put(any(WritePolicy.class), any(Key.class), any(Bin[].class));
    }

    @Test
    void repeatedCreateRacesStopAfterTheBoundedRetryLimit() {
        when(client.operate(any(WritePolicy.class), any(Key.class), any(Operation[].class)))
                .thenThrow(new AerospikeException(ResultCode.KEY_NOT_FOUND_ERROR));
        doThrow(new AerospikeException(ResultCode.KEY_EXISTS_ERROR))
                .when(client).put(any(WritePolicy.class), any(Key.class), any(Bin[].class));

        assertThatThrownBy(this::match)
                .isInstanceOfSatisfying(AerospikeException.class,
                        error -> assertThat(error.getResultCode())
                                .isEqualTo(ResultCode.KEY_EXISTS_ERROR));

        verify(client, times(5))
                .operate(any(WritePolicy.class), any(Key.class), any(Operation[].class));
        verify(client, times(5))
                .put(any(WritePolicy.class), any(Key.class), any(Bin[].class));
    }

    private MatchResult match() {
        return repository.matchOrCreate(
                "device-id", "Windows NT", "10.0", "Chrome", "120");
    }

    private static Record record(long hitCount) {
        return new Record(Map.of(
                AerospikeDeviceRepository.BIN_DEVICE_ID, "device-id",
                AerospikeDeviceRepository.BIN_HIT_COUNT, hitCount,
                AerospikeDeviceRepository.BIN_OS_NAME, "Windows NT",
                AerospikeDeviceRepository.BIN_OS_VERSION, "10.0",
                AerospikeDeviceRepository.BIN_BROWSER_NAME, "Chrome",
                AerospikeDeviceRepository.BIN_BROWSER_VERSION, "120"),
                0, 0);
    }
}