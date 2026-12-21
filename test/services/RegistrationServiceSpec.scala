/*
 * Copyright 2025 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package services

import base.SpecBase
import cats.data.EitherT
import org.mockito.ArgumentMatchers.{any, eq as eqTo}
import org.mockito.ArgumentMatchers.{any, eq as eqTo}

import org.mockito.Mockito.{reset, when}
import uk.gov.hmrc.carfaccount.config.Constants.carfRegimeName
import uk.gov.hmrc.carfaccount.connectors.RegistrationConnector
import uk.gov.hmrc.carfaccount.models.{ApiError, InternalServerError, JsonValidationError, NotFoundError, UuidGen}
import uk.gov.hmrc.carfaccount.models.requests.*
import uk.gov.hmrc.carfaccount.models.responses.*
import uk.gov.hmrc.carfaccount.services.RegistrationService

import java.util.UUID
import scala.concurrent.Future

class RegistrationServiceSpec extends SpecBase {

  val mockConnector: RegistrationConnector = mock[RegistrationConnector]
  val mockUUIDGen: UuidGen                 = mock[UuidGen]

  val testService: RegistrationService = new RegistrationService(mockConnector, clock, mockUUIDGen)

  val testFrontendRequestIndWithNino =
    RegWithNinoIndFrontendRequest(
      requiresNameMatch = true,
      IDNumber = "test-IDNumber",
      IDType = "test-Type",
      dateOfBirth = "test-DOB",
      firstName = "Colin",
      lastName = "Cranberry"
    )

  val testFrontendRequestIndWithNinoWithoutDob =
    testFrontendRequestIndWithNino.copy(dateOfBirth = "")

  val testFrontendRequestIndWithUtr =
    RegWithUtrIndFrontendRequest(
      requiresNameMatch = true,
      IDNumber = "test-IDNumber",
      IDType = "test-Type",
      firstName = "Colin",
      lastName = "Cranberry"
    )

  val testAPIResponseIndividual = RegWithIdApiResponse(
    registerWithIDResponse = RegWithIdApiResponseDetails(
      responseCommon = ResponseCommon(status = "200"),
      responseDetail = ResponseDetail(
        SAFEID = "test-SAFEID",
        address = testAddressResponse,
        individual =
          Some(IndividualResponse(firstName = "Colin", lastName = "Cranberry", middleName = Some("Pikachu"))),
        organisation = None
      )
    )
  )

  val testFrontendResponse = RegWithIdIndFrontendResponse(
    safeId = "test-SAFEID",
    firstName = "Colin",
    lastName = "Cranberry",
    middleName = Some("Pikachu"),
    address = testAddressResponse
  )

  private def testAddressResponse = AddressResponse(
    addressLine1 = "64",
    addressLine2 = Some("Zoo"),
    addressLine3 = Some("Lane"),
    addressLine4 = Some("Sixty Four"),
    postalCode = Some("G66 2AZ"),
    countryCode = "GB"
  )

  val testUserEnteredOrgWithUtrFrontendRequest = RegWithIdUserEntryOrgFrontendRequest(
    requiresNameMatch = true,
    IDNumber = "1234567890",
    IDType = "UTR",
    organisationName = "Testing Ltd",
    organisationType = "0001"
  )

  val testApiResponseUserEntryOrg = RegWithIdApiResponse(
    registerWithIDResponse = RegWithIdApiResponseDetails(
      responseCommon = ResponseCommon(status = "OK"),
      responseDetail = ResponseDetail(
        SAFEID = "test-SAFEID-org",
        address = testAddressResponse,
        individual = None,
        organisation = Some(OrganisationResponse(organisationName = "Testing Ltd", code = Some("0001")))
      )
    )
  )

  val testOrganisationFrontendResponse = RegWithIdOrgFrontendResponse(
    safeId = "test-SAFEID-org",
    organisationName = "Testing Ltd",
    code = Some("0001"),
    address = testAddressResponse
  )

  val testAutoMatchOrgWithUtrFrontendRequest = RegWithIdAutoMatchOrgFrontendRequest(
    requiresNameMatch = false,
    IDNumber = "9876543210",
    IDType = "UTR"
  )

  val testApiResponseAutoMatchOrg = RegWithIdApiResponse(
    registerWithIDResponse = RegWithIdApiResponseDetails(
      responseCommon = ResponseCommon(status = "OK"),
      responseDetail = ResponseDetail(
        SAFEID = "test-SAFEID-automatch",
        address = testAddressResponse,
        individual = None,
        organisation = Some(OrganisationResponse(organisationName = "AutoMatch Ltd", code = Some("0002")))
      )
    )
  )

  val testAutoMatchOrganisationFrontendResponse = RegWithIdOrgFrontendResponse(
    safeId = "test-SAFEID-automatch",
    organisationName = "AutoMatch Ltd",
    code = Some("0002"),
    address = testAddressResponse
  )

  val testRegWithoutIdIndFrontendRequest = RegWithoutIdIndFrontendRequest(
    firstName = "John",
    lastName = "Doe",
    dateOfBirth = "1990-01-01",
    address = AddressDetailsFrontend(
      addressLine1 = "123 Test Street",
      addressLine2 = Some("Flat 1"),
      addressLine3 = None,
      townOrCity = "France",
      postalCode = Some("75008"),
      countryCode = "FR"
    ),
    contactDetails = ContactDetailsFrontend(
      emailAddress = "john.doe@example.com",
      phoneNumber = Some("07123456789")
    )
  )

  val testRegWithoutIdOrgFrontendRequest = RegWithoutIdOrgFrontendRequest(
    organisationName = "ABC LTD",
    address = AddressDetailsFrontend(
      addressLine1 = "123 Test Street",
      addressLine2 = Some("Flat 1"),
      addressLine3 = None,
      townOrCity = "France",
      postalCode = Some("75008"),
      countryCode = "FR"
    ),
    contactDetails = ContactDetailsFrontend(
      emailAddress = "john.doe@example.com",
      phoneNumber = Some("07123456789")
    )
  )

  private def expectedIndividualWithIdRequest(
      frontendRequest: RegWithNinoIndFrontendRequest
  ): RegWithIdIndApiRequest =
    RegWithIdIndApiRequest(
      registerWithIDRequest = RegWithIdIndApiRequestDetails(
        requestCommon = RequestCommon(carfRegimeName, mockUUIDGen, clock),
        requestDetail = RequestDetailIndividual(frontendRequest)
      )
    )

  private def expectedIndividualWithUtrRequest(
      frontendRequest: RegWithUtrIndFrontendRequest
  ): RegWithIdIndApiRequest =
    RegWithIdIndApiRequest(
      registerWithIDRequest = RegWithIdIndApiRequestDetails(
        requestCommon = RequestCommon(carfRegimeName, mockUUIDGen, clock),
        requestDetail = RequestDetailIndividual(frontendRequest)
      )
    )

  private def expectedUserEntryOrgRequest(
      frontendRequest: RegWithIdUserEntryOrgFrontendRequest
  ): RegWithIdOrgApiRequest =
    RegWithIdOrgApiRequest(
      registerWithIDRequest = RegWithIdOrgApiRequestDetails(
        requestCommon = RequestCommon(carfRegimeName, mockUUIDGen, clock),
        requestDetail = RequestDetailOrgUserEntry(frontendRequest)
      )
    )

  private def expectedAutoMatchOrgRequest(
      frontendRequest: RegWithIdAutoMatchOrgFrontendRequest
  ): RegWithIdOrgApiRequest =
    RegWithIdOrgApiRequest(
      registerWithIDRequest = RegWithIdOrgApiRequestDetails(
        requestCommon = RequestCommon(carfRegimeName, mockUUIDGen, clock),
        requestDetail = RequestDetailOrgCtAutoMatch(frontendRequest)
      )
    )

  private def expectedIndWithoutIdRequest(
      frontendRequest: RegWithoutIdIndFrontendRequest
  ): RegWithoutIdApiRequest =
    RegWithoutIdApiRequest(registerWithoutIDRequest =
      RegWithoutIdApiRequestDetails(
        requestCommon = RequestCommon(carfRegimeName, mockUUIDGen, clock),
        requestDetail = RequestDetailIndividualWithoutId(
          individual = IndividualDetailsWithoutId(
            firstName = frontendRequest.firstName,
            lastName = frontendRequest.lastName,
            dateOfBirth = frontendRequest.dateOfBirth
          ),
          address = AddressDetailsApi.apply(frontendRequest.address),
          contactDetails = frontendRequest.contactDetails
        )
      )
    )

  private def expectedOrgWithoutIdRequest(
      frontendRequest: RegWithoutIdOrgFrontendRequest
  ): RegWithoutIdApiRequest =
    RegWithoutIdApiRequest(registerWithoutIDRequest =
      RegWithoutIdApiRequestDetails(
        requestCommon = RequestCommon(carfRegimeName, mockUUIDGen, clock),
        requestDetail = RequestDetailOrganisationWithoutId(
          organisation = OrganisationDetailsWithoutId(
            organisationName = frontendRequest.organisationName
          ),
          address = AddressDetailsApi.apply(frontendRequest.address),
          contactDetails = frontendRequest.contactDetails
        )
      )
    )

  override def beforeEach(): Unit = {
    super.beforeEach()
    reset(mockConnector)
    when(mockUUIDGen.randomUUID()).thenReturn(UUID(1, 2))
  }

  "RegistrationService" - {
    "registerIndividualWithNino [Nino]" - {
      "must return success frontend response when connector returns successful response to a REQ with a Dob" in {
        when(
          mockConnector.individualWithId(eqTo(expectedIndividualWithIdRequest(testFrontendRequestIndWithNino)))(any())
        )
          .thenReturn(EitherT.rightT[Future, ApiError](testAPIResponseIndividual))
        val result = testService.registerIndWithNino(testFrontendRequestIndWithNino).futureValue
        result mustBe Right(testFrontendResponse)
      }
      "must return success frontend response when connector returns successful response to a REQ without a Dob" in {
        when(
          mockConnector.individualWithId(
            eqTo(expectedIndividualWithIdRequest(testFrontendRequestIndWithNinoWithoutDob))
          )(
            any()
          )
        )
          .thenReturn(EitherT.rightT[Future, ApiError](testAPIResponseIndividual))
        val result = testService.registerIndWithNino(testFrontendRequestIndWithNinoWithoutDob).futureValue
        result mustBe Right(testFrontendResponse)
      }
      "must return not found when the connector returns a not found" in {
        when(
          mockConnector.individualWithId(eqTo(expectedIndividualWithIdRequest(testFrontendRequestIndWithNino)))(any())
        )
          .thenReturn(EitherT.leftT[Future, RegWithIdApiResponse](NotFoundError))
        val result = testService.registerIndWithNino(testFrontendRequestIndWithNino).futureValue
        result mustBe Left(NotFoundError)
      }
      "must return an internal server error when the connector encounters an unexpected error" in {
        when(
          mockConnector.individualWithId(eqTo(expectedIndividualWithIdRequest(testFrontendRequestIndWithNino)))(any())
        )
          .thenReturn(EitherT.leftT[Future, RegWithIdApiResponse](InternalServerError))
        val result = testService.registerIndWithNino(testFrontendRequestIndWithNino).futureValue
        result mustBe Left(InternalServerError)
      }
      "must return an json validation error when the connector cannot parse the response" in {
        when(
          mockConnector.individualWithId(eqTo(expectedIndividualWithIdRequest(testFrontendRequestIndWithNino)))(any())
        )
          .thenReturn(EitherT.leftT[Future, RegWithIdApiResponse](JsonValidationError))
        val result = testService.registerIndWithNino(testFrontendRequestIndWithNino).futureValue
        result mustBe Left(JsonValidationError)
      }
    }

    "registerIndividualWithUtr" - {
      "must return success frontend response model when the connector returns a successful response" in {
        when(
          mockConnector.individualWithId(eqTo(expectedIndividualWithUtrRequest(testFrontendRequestIndWithUtr)))(any())
        )
          .thenReturn(EitherT.rightT[Future, ApiError](testAPIResponseIndividual))
        val result = testService.registerIndWithUtr(testFrontendRequestIndWithUtr).futureValue
        result mustBe Right(testFrontendResponse)
      }
      "must return not found when the connector returns a not found" in {
        when(
          mockConnector.individualWithId(eqTo(expectedIndividualWithUtrRequest(testFrontendRequestIndWithUtr)))(any())
        )
          .thenReturn(EitherT.leftT[Future, RegWithIdApiResponse](NotFoundError))
        val result = testService.registerIndWithUtr(testFrontendRequestIndWithUtr).futureValue
        result mustBe Left(NotFoundError)
      }
      "must return an internal server error when the connector encounters an unexpected error" in {
        when(
          mockConnector.individualWithId(eqTo(expectedIndividualWithUtrRequest(testFrontendRequestIndWithUtr)))(any())
        )
          .thenReturn(EitherT.leftT[Future, RegWithIdApiResponse](InternalServerError))
        val result = testService.registerIndWithUtr(testFrontendRequestIndWithUtr).futureValue
        result mustBe Left(InternalServerError)
      }
      "must return an json validation error when the connector cannot parse the response" in {
        when(
          mockConnector.individualWithId(eqTo(expectedIndividualWithUtrRequest(testFrontendRequestIndWithUtr)))(any())
        )
          .thenReturn(EitherT.leftT[Future, RegWithIdApiResponse](JsonValidationError))
        val result = testService.registerIndWithUtr(testFrontendRequestIndWithUtr).futureValue
        result mustBe Left(JsonValidationError)
      }
    }

    "registerUserEnteredOrganisationWithId" - {
      "must return success frontend response when the connector returns a successful response" in {
        when(
          mockConnector.organisationWithID(
            eqTo(expectedUserEntryOrgRequest(testUserEnteredOrgWithUtrFrontendRequest))
          )(
            any()
          )
        )
          .thenReturn(EitherT.rightT[Future, ApiError](testApiResponseUserEntryOrg))

        val result =
          testService.registerUserEntryOrgWithId(testUserEnteredOrgWithUtrFrontendRequest).futureValue

        result mustBe Right(testOrganisationFrontendResponse)
      }

      "must return not found when the connector returns a not found error" in {
        when(
          mockConnector.organisationWithID(
            eqTo(expectedUserEntryOrgRequest(testUserEnteredOrgWithUtrFrontendRequest))
          )(
            any()
          )
        )
          .thenReturn(EitherT.leftT[Future, RegWithIdApiResponse](NotFoundError))

        val result =
          testService.registerUserEntryOrgWithId(testUserEnteredOrgWithUtrFrontendRequest).futureValue

        result mustBe Left(NotFoundError)
      }

      "must return an internal server error when the connector returns an unexpected error" in {
        when(
          mockConnector.organisationWithID(
            eqTo(expectedUserEntryOrgRequest(testUserEnteredOrgWithUtrFrontendRequest))
          )(
            any()
          )
        )
          .thenReturn(EitherT.leftT[Future, RegWithIdApiResponse](InternalServerError))

        val result =
          testService.registerUserEntryOrgWithId(testUserEnteredOrgWithUtrFrontendRequest).futureValue

        result mustBe Left(InternalServerError)
      }

      "must return a json validation error when the connector cannot parse the response" in {
        when(
          mockConnector.organisationWithID(
            eqTo(expectedUserEntryOrgRequest(testUserEnteredOrgWithUtrFrontendRequest))
          )(
            any()
          )
        )
          .thenReturn(EitherT.leftT[Future, RegWithIdApiResponse](JsonValidationError))

        val result =
          testService.registerUserEntryOrgWithId(testUserEnteredOrgWithUtrFrontendRequest).futureValue

        result mustBe Left(JsonValidationError)
      }
    }

    "registerAutoMatchOrganisationWithId" - {
      "must return success frontend response when the connector returns a successful response" in {
        when(
          mockConnector.organisationWithID(eqTo(expectedAutoMatchOrgRequest(testAutoMatchOrgWithUtrFrontendRequest)))(
            any()
          )
        )
          .thenReturn(EitherT.rightT[Future, ApiError](testApiResponseAutoMatchOrg))

        val result =
          testService.registerAutoMatchOrgWithId(testAutoMatchOrgWithUtrFrontendRequest).futureValue

        result mustBe Right(testAutoMatchOrganisationFrontendResponse)
      }

      "must return not found when the connector returns a not found error" in {
        when(
          mockConnector.organisationWithID(eqTo(expectedAutoMatchOrgRequest(testAutoMatchOrgWithUtrFrontendRequest)))(
            any()
          )
        )
          .thenReturn(EitherT.leftT[Future, RegWithIdApiResponse](NotFoundError))

        val result =
          testService.registerAutoMatchOrgWithId(testAutoMatchOrgWithUtrFrontendRequest).futureValue

        result mustBe Left(NotFoundError)
      }

      "must return an internal server error when the connector returns an unexpected error" in {
        when(
          mockConnector.organisationWithID(eqTo(expectedAutoMatchOrgRequest(testAutoMatchOrgWithUtrFrontendRequest)))(
            any()
          )
        )
          .thenReturn(EitherT.leftT[Future, RegWithIdApiResponse](InternalServerError))

        val result =
          testService.registerAutoMatchOrgWithId(testAutoMatchOrgWithUtrFrontendRequest).futureValue

        result mustBe Left(InternalServerError)
      }

      "must return a json validation error when the connector cannot parse the response" in {
        when(
          mockConnector.organisationWithID(eqTo(expectedAutoMatchOrgRequest(testAutoMatchOrgWithUtrFrontendRequest)))(
            any()
          )
        )
          .thenReturn(EitherT.leftT[Future, RegWithIdApiResponse](JsonValidationError))

        val result =
          testService.registerAutoMatchOrgWithId(testAutoMatchOrgWithUtrFrontendRequest).futureValue

        result mustBe Left(JsonValidationError)
      }
    }

    "registerIndWithoutId" - {

      "must return success frontend response when the connector returns a successful response" in {

        val apiResponse = RegWithoutIdApiResponse(registerWithoutIDResponse =
          RegWithoutIdApiResponseDetails(
            responseCommon = ResponseCommon(status = "OK"),
            responseDetail = RegWithoutIdApiResponseDetail(
              SAFEID = "SAFE123456"
            )
          )
        )

        when(
          mockConnector.registerWithoutId(eqTo(expectedIndWithoutIdRequest(testRegWithoutIdIndFrontendRequest)))(
            any()
          )
        )
          .thenReturn(EitherT.rightT[Future, ApiError](apiResponse))

        val result = testService.registerIndWithoutId(testRegWithoutIdIndFrontendRequest).value.futureValue

        result mustBe Right(RegWithoutIdFrontendResponse("SAFE123456"))
      }

      "return error when connector returns an error" in {

        when(
          mockConnector.registerWithoutId(eqTo(expectedIndWithoutIdRequest(testRegWithoutIdIndFrontendRequest)))(
            any()
          )
        )
          .thenReturn(EitherT.leftT[Future, RegWithoutIdApiResponseDetails](NotFoundError))

        val result = testService.registerIndWithoutId(testRegWithoutIdIndFrontendRequest).value.futureValue

        result mustBe Left(NotFoundError)
      }

      "must return an internal server error when the connector returns an internal server error" in {
        when(
          mockConnector.registerWithoutId(eqTo(expectedIndWithoutIdRequest(testRegWithoutIdIndFrontendRequest)))(
            any()
          )
        )
          .thenReturn(EitherT.leftT[Future, RegWithoutIdApiResponseDetails](InternalServerError))

        val result = testService.registerIndWithoutId(testRegWithoutIdIndFrontendRequest).value.futureValue
        result mustBe Left(InternalServerError)
      }

      "must return a json validation error when the connector returns json validation error" in {
        when(
          mockConnector.registerWithoutId(eqTo(expectedIndWithoutIdRequest(testRegWithoutIdIndFrontendRequest)))(
            any()
          )
        )
          .thenReturn(EitherT.leftT[Future, RegWithoutIdApiResponseDetails](JsonValidationError))

        val result = testService.registerIndWithoutId(testRegWithoutIdIndFrontendRequest).value.futureValue
        result mustBe Left(JsonValidationError)
      }
    }

    "registerOrgWithoutId" - {

      "must return success frontend response when the connector returns a successful response" in {

        val apiResponse = RegWithoutIdApiResponse(registerWithoutIDResponse =
          RegWithoutIdApiResponseDetails(
            responseCommon = ResponseCommon(status = "OK"),
            responseDetail = RegWithoutIdApiResponseDetail(
              SAFEID = "SAFE123456"
            )
          )
        )

        when(
          mockConnector.registerWithoutId(eqTo(expectedOrgWithoutIdRequest(testRegWithoutIdOrgFrontendRequest)))(
            any()
          )
        )
          .thenReturn(EitherT.rightT[Future, ApiError](apiResponse))

        val result = testService.registerOrgWithoutId(testRegWithoutIdOrgFrontendRequest).value.futureValue

        result mustBe Right(RegWithoutIdFrontendResponse("SAFE123456"))
      }

      "return error when connector returns an error" in {

        when(
          mockConnector.registerWithoutId(eqTo(expectedOrgWithoutIdRequest(testRegWithoutIdOrgFrontendRequest)))(
            any()
          )
        )
          .thenReturn(EitherT.leftT[Future, RegWithoutIdApiResponseDetails](NotFoundError))

        val result = testService.registerOrgWithoutId(testRegWithoutIdOrgFrontendRequest).value.futureValue

        result mustBe Left(NotFoundError)
      }

      "must return an internal server error when the connector returns an internal server error" in {
        when(
          mockConnector.registerWithoutId(eqTo(expectedOrgWithoutIdRequest(testRegWithoutIdOrgFrontendRequest)))(
            any()
          )
        )
          .thenReturn(EitherT.leftT[Future, RegWithoutIdApiResponseDetails](InternalServerError))

        val result = testService.registerOrgWithoutId(testRegWithoutIdOrgFrontendRequest).value.futureValue
        result mustBe Left(InternalServerError)
      }

      "must return a json validation error when the connector returns json validation error" in {
        when(
          mockConnector.registerWithoutId(eqTo(expectedOrgWithoutIdRequest(testRegWithoutIdOrgFrontendRequest)))(
            any()
          )
        )
          .thenReturn(EitherT.leftT[Future, RegWithoutIdApiResponseDetails](JsonValidationError))

        val result = testService.registerOrgWithoutId(testRegWithoutIdOrgFrontendRequest).value.futureValue
        result mustBe Left(JsonValidationError)
      }
    }
  }
}
